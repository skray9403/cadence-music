use crate::protocol::QueueTrack;
use serde_json::{json, Value};
use std::io::Read;
use std::time::Duration;

#[derive(Debug, Clone)]
pub struct LyricLine {
    pub time_ms: u64,
    pub text: String,
}

pub fn search_songs(query: &str) -> Vec<QueueTrack> {
    let body = json!({
        "context": {
            "client": {
                "clientName": "WEB_REMIX",
                "clientVersion": "1.20260101.01.00",
                "hl": "en",
                "gl": "US"
            }
        },
        "query": query,
        "params": "EgWKAQIIAWoMEAMQBBAJEAoQBRAV"
    });

    let agent = ureq::AgentBuilder::new()
        .timeout(Duration::from_secs(8))
        .build();
    let Ok(resp) = agent
        .post("https://music.youtube.com/youtubei/v1/search?prettyPrint=false")
        .set("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36")
        .set("Origin", "https://music.youtube.com")
        .set("Referer", "https://music.youtube.com/")
        .send_json(body)
    else {
        return Vec::new();
    };
    let Ok(root) = resp.into_json::<Value>() else {
        return Vec::new();
    };
    let mut results = Vec::new();
    collect_tracks(&root, &mut results);
    results
}

fn collect_tracks(val: &Value, out: &mut Vec<QueueTrack>) {
    if out.len() >= 25 {
        return;
    }
    match val {
        Value::Object(map) => {
            if let Some(renderer) = map.get("musicResponsiveListItemRenderer") {
                if let Some(t) = parse_song_renderer(renderer) {
                    if !out.iter().any(|x| x.video_id == t.video_id) {
                        out.push(t);
                    }
                }
            }
            for v in map.values() {
                collect_tracks(v, out);
            }
        }
        Value::Array(arr) => {
            for v in arr {
                collect_tracks(v, out);
            }
        }
        _ => {}
    }
}

fn parse_song_renderer(r: &Value) -> Option<QueueTrack> {
    let video_id = r
        .pointer("/playlistItemData/videoId")
        .and_then(Value::as_str)
        .or_else(|| {
            r.pointer("/overlay/musicItemThumbnailOverlayRenderer/content/musicPlayButtonRenderer/playNavigationEndpoint/watchEndpoint/videoId")
                .and_then(Value::as_str)
        })?
        .to_string();

    let cols = r.get("flexColumns")?.as_array()?;
    let title = cols
        .first()
        .and_then(|c| c.pointer("/musicResponsiveListItemFlexColumnRenderer/text/runs/0/text"))
        .and_then(Value::as_str)?
        .to_string();

    let mut artist = "YouTube Music".to_string();
    let mut duration_sec = 0u64;
    if let Some(runs) = cols
        .get(1)
        .and_then(|c| c.pointer("/musicResponsiveListItemFlexColumnRenderer/text/runs"))
        .and_then(Value::as_array)
    {
        for run in runs {
            let txt = run.get("text").and_then(Value::as_str).unwrap_or("").trim();
            if txt.is_empty() || txt == "•" || txt == "Song" || txt == "Video" {
                continue;
            }
            if let Some(secs) = parse_mm_ss(txt) {
                duration_sec = secs;
            } else if artist == "YouTube Music" {
                artist = txt.to_string();
            }
        }
    }

    let thumb = r
        .pointer("/thumbnail/musicThumbnailRenderer/thumbnail/thumbnails")
        .and_then(Value::as_array)
        .and_then(|arr| arr.last())
        .and_then(|t| t.get("url"))
        .and_then(Value::as_str)
        .map(|s| s.replace("w120-h120", "w544-h544").replace("w60-h60", "w544-h544"));

    Some(QueueTrack {
        video_id,
        title,
        artists: vec![artist],
        duration_sec,
        thumbnail_url: thumb,
    })
}

fn parse_mm_ss(s: &str) -> Option<u64> {
    let parts: Vec<&str> = s.split(':').collect();
    if parts.len() == 2 {
        let m = parts[0].parse::<u64>().ok()?;
        let sec = parts[1].parse::<u64>().ok()?;
        Some(m * 60 + sec)
    } else if parts.len() == 3 {
        let h = parts[0].parse::<u64>().ok()?;
        let m = parts[1].parse::<u64>().ok()?;
        let sec = parts[2].parse::<u64>().ok()?;
        Some(h * 3600 + m * 60 + sec)
    } else {
        None
    }
}

pub fn fetch_image_bytes(url: &str) -> Option<Vec<u8>> {
    let agent = ureq::AgentBuilder::new()
        .timeout(Duration::from_secs(6))
        .build();
    let resp = agent.get(url).call().ok()?;
    let mut buf = Vec::new();
    resp.into_reader().take(4 * 1024 * 1024).read_to_end(&mut buf).ok()?;
    if buf.is_empty() { None } else { Some(buf) }
}

pub fn fetch_synced_lyrics(title: &str, artist: &str) -> Vec<LyricLine> {
    let agent = ureq::AgentBuilder::new()
        .timeout(Duration::from_secs(6))
        .build();
    let Ok(resp) = agent
        .get("https://lrclib.net/api/get")
        .query("track_name", title)
        .query("artist_name", artist)
        .call()
    else {
        return Vec::new();
    };
    let Ok(json) = resp.into_json::<Value>() else {
        return Vec::new();
    };
    let Some(lrc) = json.get("syncedLyrics").and_then(Value::as_str) else {
        return Vec::new();
    };
    parse_lrc(lrc)
}

fn parse_lrc(lrc: &str) -> Vec<LyricLine> {
    let mut lines = Vec::new();
    for raw in lrc.lines() {
        let raw = raw.trim();
        if !raw.starts_with('[') {
            continue;
        }
        let Some(end) = raw.find(']') else { continue };
        let ts = &raw[1..end];
        let text = raw[end + 1..].trim().to_string();
        if text.is_empty() {
            continue;
        }
        let mut parts = ts.split(':');
        let (Some(min_s), Some(sec_s)) = (parts.next(), parts.next()) else { continue };
        let Ok(min) = min_s.parse::<u64>() else { continue };
        let Ok(sec) = sec_s.parse::<f64>() else { continue };
        let time_ms = min * 60_000 + (sec * 1000.0) as u64;
        lines.push(LyricLine { time_ms, text });
    }
    lines
}
