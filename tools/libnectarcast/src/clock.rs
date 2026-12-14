use std::collections::VecDeque;
use std::sync::OnceLock;
use std::time::Instant;

static MONOTONIC_EPOCH: OnceLock<Instant> = OnceLock::new();

/// Returns monotonic microseconds since process-local epoch.
pub fn now_monotonic_us() -> u64 {
    let start = MONOTONIC_EPOCH.get_or_init(Instant::now);
    start.elapsed().as_micros() as u64
}

/// Single NTP/PTP-style 4-timestamp clock sample.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct ClockSample {
    pub rtt_us: u64,
    /// Estimated offset such that `local_us + offset_us ≈ peer_us`.
    pub offset_us: i64,
}

impl ClockSample {
    pub fn from_timestamps(t1_us: u64, t2_us: u64, t3_us: u64, t4_us: u64) -> Self {
        let local_elapsed = t4_us.saturating_sub(t1_us);
        let peer_dwell = t3_us.saturating_sub(t2_us);
        let rtt_us = local_elapsed.saturating_sub(peer_dwell);

        let d1 = (t2_us as i128) - (t1_us as i128);
        let d2 = (t3_us as i128) - (t4_us as i128);
        let offset = (d1 + d2) / 2;
        let offset_us = offset.clamp(i64::MIN as i128, i64::MAX as i128) as i64;

        Self { rtt_us, offset_us }
    }
}

/// Robust rolling clock-sync filter that rejects high-RTT jitter spikes.
#[derive(Debug, Clone)]
pub struct ClockSyncFilter {
    window: VecDeque<ClockSample>,
    max_samples: usize,
    smoothed_offset_us: i64,
    min_rtt_us: u64,
    jitter_us: u64,
}

impl Default for ClockSyncFilter {
    fn default() -> Self {
        Self::new(16)
    }
}

impl ClockSyncFilter {
    pub fn new(max_samples: usize) -> Self {
        Self {
            window: VecDeque::with_capacity(max_samples.max(1)),
            max_samples: max_samples.max(1),
            smoothed_offset_us: 0,
            min_rtt_us: 0,
            jitter_us: 0,
        }
    }

    pub fn record(&mut self, sample: ClockSample) {
        if self.window.len() == self.max_samples {
            self.window.pop_front();
        }
        self.window.push_back(sample);
        self.recompute();
    }

    fn recompute(&mut self) {
        if self.window.is_empty() {
            return;
        }

        let mut sorted_by_rtt: Vec<ClockSample> = self.window.iter().copied().collect();
        sorted_by_rtt.sort_by_key(|s| s.rtt_us);

        self.min_rtt_us = sorted_by_rtt[0].rtt_us;
        let max_rtt = sorted_by_rtt[sorted_by_rtt.len() - 1].rtt_us;
        self.jitter_us = max_rtt.saturating_sub(self.min_rtt_us);

        let keep = (sorted_by_rtt.len() / 2).max(1);
        let mut best_offsets: Vec<i64> = sorted_by_rtt[..keep]
            .iter()
            .map(|s| s.offset_us)
            .collect();
        best_offsets.sort_unstable();

        let median_offset = best_offsets[best_offsets.len() / 2];
        if self.window.len() == 1 {
            self.smoothed_offset_us = median_offset;
        } else {
            let delta = (median_offset as i128) - (self.smoothed_offset_us as i128);
            self.smoothed_offset_us = ((self.smoothed_offset_us as i128) + delta / 4)
                .clamp(i64::MIN as i128, i64::MAX as i128) as i64;
        }
    }

    pub fn sample_count(&self) -> usize {
        self.window.len()
    }

    pub fn smoothed_offset_us(&self) -> i64 {
        self.smoothed_offset_us
    }

    pub fn min_rtt_us(&self) -> u64 {
        self.min_rtt_us
    }

    pub fn jitter_us(&self) -> u64 {
        self.jitter_us
    }

    pub fn peer_to_local_us(&self, peer_us: u64) -> u64 {
        let local = (peer_us as i128) - (self.smoothed_offset_us as i128);
        local.max(0) as u64
    }

    pub fn local_to_peer_us(&self, local_us: u64) -> u64 {
        let peer = (local_us as i128) + (self.smoothed_offset_us as i128);
        peer.max(0) as u64
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn computes_exact_offset_and_rejects_rtt_spike() {
        let mut filter = ClockSyncFilter::new(8);
        for i in 0..4 {
            let t1 = 10_000 + i * 1_000;
            let t2 = t1 + 50_000 + 200;
            let t3 = t2 + 50;
            let t4 = t1 + 400 + 50;
            filter.record(ClockSample::from_timestamps(t1, t2, t3, t4));
        }
        filter.record(ClockSample::from_timestamps(20_000, 70_200, 70_250, 30_450));

        assert_eq!(filter.min_rtt_us(), 400);
        assert!((filter.smoothed_offset_us() - 50_000).abs() <= 5);
        assert_eq!(
            filter.peer_to_local_us(60_000),
            (60_000 - filter.smoothed_offset_us()) as u64
        );
    }
}
