//! Low-overhead FPS estimator fed by the game's cumulative rendered-frame count.
use std::time::{Duration, Instant};

/// Exponential moving-average FPS counter.
/// The host samples the cumulative frame count; no Android/UI frame callback is involved.
pub struct FastFpsCounter {
    last_sample: Instant,
    last_frame_count: u64,
    fps: f64,
    initialized: bool,
}

impl FastFpsCounter {
    pub fn new() -> Self {
        Self {
            last_sample: Instant::now(),
            last_frame_count: 0,
            fps: 0.0,
            initialized: false,
        }
    }

    /// Update from a cumulative game frame count and return the smoothed FPS.
    pub fn sample(&mut self, frame_count: u64) -> i32 {
        self.sample_at(frame_count, Instant::now())
    }

    fn sample_at(&mut self, frame_count: u64, now: Instant) -> i32 {
        if !self.initialized || frame_count < self.last_frame_count {
            self.last_sample = now;
            self.last_frame_count = frame_count;
            self.fps = 0.0;
            self.initialized = true;
            return 0;
        }

        let elapsed = now.duration_since(self.last_sample).as_secs_f64();
        let elapsed_frames = frame_count - self.last_frame_count;
        self.last_sample = now;
        self.last_frame_count = frame_count;

        if elapsed > 0.0 {
            let instant_fps = elapsed_frames as f64 / elapsed;
            const ALPHA: f64 = 0.25;
            self.fps = if self.fps == 0.0 {
                instant_fps
            } else {
                self.fps + ALPHA * (instant_fps - self.fps)
            };
        }

        self.fps.round().clamp(0.0, i32::MAX as f64) as i32
    }
}

#[cfg(test)]
mod tests {
    use super::FastFpsCounter;
    use std::time::{Duration, Instant};

    #[test]
    fn measures_game_frames_and_smooths_changes() {
        let start = Instant::now();
        let mut counter = FastFpsCounter::new();
        assert_eq!(counter.sample_at(100, start), 0);
        assert_eq!(counter.sample_at(160, start + Duration::from_secs(1)), 60);
        assert_eq!(counter.sample_at(220, start + Duration::from_secs(2)), 60);
        assert_eq!(counter.sample_at(280, start + Duration::from_secs(3)), 60);
    }

    #[test]
    fn resets_when_frame_counter_goes_backwards() {
        let start = Instant::now();
        let mut counter = FastFpsCounter::new();
        counter.sample_at(100, start);
        assert_eq!(counter.sample_at(10, start + Duration::from_millis(500)), 0);
        assert_eq!(counter.sample_at(40, start + Duration::from_secs(1)), 60);
    }
}
