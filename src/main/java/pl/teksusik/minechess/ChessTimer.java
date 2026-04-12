package pl.teksusik.minechess;

import com.github.bhlangonijr.chesslib.Side;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public class ChessTimer {
    private final Map<Side, Duration> remaining = new HashMap<>();
    private final Duration initial;
    private final Duration increment;
    private Side running;
    private Instant lastTick;

    public ChessTimer(Duration initial, Duration increment) {
        this.remaining.put(Side.WHITE, initial);
        this.remaining.put(Side.BLACK, initial);
        this.initial = initial;
        this.increment = increment;
        this.running = null;
    }

    public void start(Side side) {
        this.running = side;
        this.lastTick = Instant.now();
    }

    public void switchSide() {
        if (this.running == null) {
            return;
        }

        Duration elapsed = Duration.between(this.lastTick, Instant.now());

        this.remaining.merge(this.running, elapsed.negated().plus(this.increment), Duration::plus);

        this.running = this.running == Side.WHITE ? Side.BLACK : Side.WHITE;
        this.lastTick = Instant.now();
    }

    public boolean isExpired(Side side) {
        return getRemaining(side).isNegative() || getRemaining(side).isZero();
    }

    public Duration getRemaining(Side side) {
        Duration remaining = this.remaining.get(side);
        if (this.running == side) {
            remaining = remaining.minus(Duration.between(this.lastTick, Instant.now()));
        }
        return remaining.isNegative() ? Duration.ZERO : remaining;
    }

    public String formatTime(Side side) {
        Duration rem = getRemaining(side);
        long minutes = rem.toMinutes();
        long seconds = rem.toSecondsPart();
        return String.format("%02d:%02d", minutes, seconds);
    }

    public void stop() {
        if (this.running != null) {
            Duration elapsed = Duration.between(this.lastTick, Instant.now());
            this.remaining.merge(this.running, elapsed.negated(), Duration::plus);
            this.running = null;
        }
    }

    public Side getRunning() {
        return this.running;
    }

    public Duration getInitial() {
        return initial;
    }

    public Duration getIncrement() {
        return increment;
    }
}
