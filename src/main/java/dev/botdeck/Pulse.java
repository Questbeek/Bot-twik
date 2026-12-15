package dev.botdeck;

// Fractional click budget. Drop missed ticks instead of issuing catch-up bursts.
final class Pulse {
  private long previous, period, remainder;

  int count(long now, long interval) {
    if (period != interval) {
      period = interval;
      previous = now;
      remainder = Math.max(50000000L, interval);
    } else {
      long elapsed = Math.clamp(now - previous, 0L, 60000000L);
      previous = now;
      // High rates run on simulation ticks so render jitter cannot discard clicks.
      remainder += interval < 50_000_000L ? 50_000_000L : elapsed;
    }
    int n = (int) Math.min(25, remainder / period);
    remainder = Math.min(remainder - n * period, period - 1);
    return n;
  }

  void reset() {
    period = 0;
    remainder = 0;
  }
}
