use crate::clock::ClockSyncFilter;
use crate::wire::AudioCodec;
use std::collections::BTreeMap;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct AudioFrame {
    pub stream_seq: u32,
    pub pts_us: u64,
    pub codec: AudioCodec,
    pub data: Vec<u8>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum PlayoutDecision {
    Play(AudioFrame),
    Wait(u64),
    ConcealMissing { missing_seq: u32 },
    Buffering,
}

/// Ordered, bounded audio jitter buffer with clock-sync-aware playout scheduling.
pub struct JitterBuffer {
    frames: BTreeMap<u32, AudioFrame>,
    max_frames: usize,
    target_latency_us: u64,
    max_reorder_gap: u32,
    next_play_seq: Option<u32>,
    primed: bool,
    min_prefill_frames: usize,
}

impl JitterBuffer {
    pub fn new(target_latency_us: u64, min_prefill_frames: usize, max_frames: usize) -> Self {
        Self {
            frames: BTreeMap::new(),
            max_frames: max_frames.max(8),
            target_latency_us,
            max_reorder_gap: 4,
            next_play_seq: None,
            primed: false,
            min_prefill_frames: min_prefill_frames.max(1),
        }
    }

    pub fn push(&mut self, frame: AudioFrame) -> bool {
        if let Some(expected) = self.next_play_seq {
            if frame.stream_seq < expected {
                if self.primed {
                    return false;
                }
                self.next_play_seq = Some(frame.stream_seq);
            }
        }
        if self.frames.contains_key(&frame.stream_seq) {
            return false;
        }
        if self.frames.len() >= self.max_frames {
            if let Some(oldest_seq) = self.frames.keys().next().copied() {
                self.frames.remove(&oldest_seq);
                if self.next_play_seq == Some(oldest_seq) {
                    self.next_play_seq = Some(oldest_seq.saturating_add(1));
                }
            }
        }
        if self.next_play_seq.is_none() {
            self.next_play_seq = Some(frame.stream_seq);
        }
        self.frames.insert(frame.stream_seq, frame);
        if !self.primed && self.frames.len() >= self.min_prefill_frames {
            self.primed = true;
        }
        true
    }

    pub fn len(&self) -> usize {
        self.frames.len()
    }

    pub fn is_empty(&self) -> bool {
        self.frames.is_empty()
    }

    pub fn pop_ready(&mut self, now_local_us: u64, clock: &ClockSyncFilter) -> PlayoutDecision {
        if !self.primed || self.frames.is_empty() {
            return PlayoutDecision::Buffering;
        }

        let expected = match self.next_play_seq {
            Some(seq) => seq,
            None => return PlayoutDecision::Buffering,
        };

        if let Some(frame) = self.frames.get(&expected) {
            let local_pts = clock.peer_to_local_us(frame.pts_us);
            let play_at = local_pts.saturating_add(self.target_latency_us);
            if now_local_us >= play_at {
                let frame = self.frames.remove(&expected).unwrap();
                self.next_play_seq = Some(expected.saturating_add(1));
                PlayoutDecision::Play(frame)
            } else {
                PlayoutDecision::Wait(play_at - now_local_us)
            }
        } else if let Some((&first_avail_seq, first_avail)) = self.frames.iter().next() {
            let gap = first_avail_seq.saturating_sub(expected);
            let avail_play_at = clock
                .peer_to_local_us(first_avail.pts_us)
                .saturating_add(self.target_latency_us);
            if gap > self.max_reorder_gap || now_local_us >= avail_play_at {
                self.next_play_seq = Some(expected.saturating_add(1));
                PlayoutDecision::ConcealMissing {
                    missing_seq: expected,
                }
            } else {
                PlayoutDecision::Wait(avail_play_at.saturating_sub(now_local_us))
            }
        } else {
            PlayoutDecision::Buffering
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::clock::ClockSample;

    #[test]
    fn reorders_and_conceals_missing_frames() {
        let mut clock = ClockSyncFilter::new(4);
        clock.record(ClockSample::from_timestamps(1000, 1100, 1100, 1200));

        let mut jb = JitterBuffer::new(20_000, 2, 32);
        assert!(jb.push(AudioFrame {
            stream_seq: 2,
            pts_us: 120_000,
            codec: AudioCodec::Opus48k,
            data: vec![2],
        }));
        assert_eq!(jb.pop_ready(200_000, &clock), PlayoutDecision::Buffering);

        assert!(jb.push(AudioFrame {
            stream_seq: 1,
            pts_us: 100_000,
            codec: AudioCodec::Opus48k,
            data: vec![1],
        }));
        assert_eq!(jb.pop_ready(115_000, &clock), PlayoutDecision::Wait(5_000));

        match jb.pop_ready(120_000, &clock) {
            PlayoutDecision::Play(f) => assert_eq!(f.stream_seq, 1),
            other => panic!("expected Play(1), got {other:?}"),
        }
        match jb.pop_ready(140_000, &clock) {
            PlayoutDecision::Play(f) => assert_eq!(f.stream_seq, 2),
            other => panic!("expected Play(2), got {other:?}"),
        }

        assert!(jb.push(AudioFrame {
            stream_seq: 4,
            pts_us: 160_000,
            codec: AudioCodec::Opus48k,
            data: vec![4],
        }));
        assert_eq!(
            jb.pop_ready(180_000, &clock),
            PlayoutDecision::ConcealMissing { missing_seq: 3 }
        );
        match jb.pop_ready(180_000, &clock) {
            PlayoutDecision::Play(f) => assert_eq!(f.stream_seq, 4),
            other => panic!("expected Play(4), got {other:?}"),
        }
    }
}
