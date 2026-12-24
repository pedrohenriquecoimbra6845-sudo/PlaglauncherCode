use std::time::Instant;

pub struct FastFpsCounter {
    last_frame: Instant,
    fps: f64,
}

impl FastFpsCounter {
    pub fn new() -> Self {
        Self {
            last_frame: Instant::now(),
            fps: 0.0,
        }
    }

    pub fn tick(&mut self) -> u32 {
        let now = Instant::now();
        let delta = now.duration_since(self.last_frame).as_secs_f64();
        self.last_frame = now;

        if delta > 0.0 {
            let instant_fps = 1.0 / delta;
            // Fator 0.25 faz o número responder quase na hora a picos altos
            self.fps = if self.fps == 0.0 {
                instant_fps
            } else {
                self.fps + 0.25 * (instant_fps - self.fps)
            };
        }

        self.fps.round() as u32
    }
}

impl Default for FastFpsCounter {
    fn default() -> Self {
        Self::new()
    }
}

#[cfg(test)]
mod tests {
    use super::FastFpsCounter;
    use std::thread::sleep;
    use std::time::Duration;

    #[test]
    fn follows_the_pace_of_the_ticks() {
        let mut counter = FastFpsCounter::new();
        let mut last = 0;
        for _ in 0..20 {
            sleep(Duration::from_millis(10));
            last = counter.tick();
        }
        // about 100 ticks per second (the sleep is never exact, so the range is wide)
        assert!(last > 20 && last < 140, "fps was {last}");
    }
}
