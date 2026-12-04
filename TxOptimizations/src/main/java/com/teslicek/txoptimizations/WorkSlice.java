package com.teslicek.txoptimizations;

public final class WorkSlice {

    private final long least;

    private long    deadline;
    private long    stoppedAt;
    private boolean started;
    private boolean stopped;

    public WorkSlice(long leastNanos) {
        this.least = leastNanos;
    }

    public void begin() {
        this.started = false;
    }

    public boolean isOver() {
        long now = System.nanoTime();

        if (!this.started) {
            this.started  = true;
            this.deadline = now + Math.max(this.least, this.stopped ? (now - this.stoppedAt) / 2L : 0L);
            this.stopped  = false;

            return false;
        }

        if (now < this.deadline)
            return false;

        this.stopped   = true;
        this.stoppedAt = now;

        return true;
    }
}
