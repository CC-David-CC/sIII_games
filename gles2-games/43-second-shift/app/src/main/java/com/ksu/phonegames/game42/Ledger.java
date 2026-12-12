package com.ksu.phonegames.game42;

import java.util.ArrayList;
import java.util.List;

/** Simulation-thread outbox. Only committed facts go here, never inputs or frame samples.
 * The store takes ownership of a batch at the same tick it captures the city. */
public final class Ledger {
    public static final class Change {
        public final int tick, shift, incident, actor, subject;
        public final String kind, detail;

        private Change(int tick, int shift, String kind, int incident, int actor, int subject, String detail) {
            this.tick = tick;
            this.shift = shift;
            this.kind = kind;
            this.incident = incident;
            this.actor = actor;
            this.subject = subject;
            this.detail = detail;
        }
    }

    private ArrayList<Change> outbox = new ArrayList<>();

    public void event(int tick, int shift, String kind, int incident, int actor, int subject, String detail) {
        outbox.add(new Change(tick, shift, kind, incident, actor, subject, detail));
    }

    public int pending() { return outbox.size(); }

    public List<Change> drain() {
        ArrayList<Change> batch = outbox;
        outbox = new ArrayList<>();
        return batch;
    }
}
