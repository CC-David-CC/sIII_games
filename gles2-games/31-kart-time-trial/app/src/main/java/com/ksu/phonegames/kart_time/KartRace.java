package com.ksu.phonegames.kart_time;

/** Fixed-step simulation shared by the game and desktop regression runs. */
final class KartRace implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    static final double STEP = 1.0 / 120;
    static final double LIMIT = 12;
    // Encloses the axles, spoiler and four tires at every heading.
    static final double RADIUS = 0.65;
    static final double GRIP = 15.0;
    transient Circuit track;
    final boolean assisted;
    final int lapCount;
    final double[] times;
    double x, z, yaw, speed, elapsed, steering, split, impact, best;
    int nearest, laps, hits;
    int nextGate = 1;
    boolean grass, wrongWay, invalid;
    private double impactCooldown;
    int escapeDirection;
    private boolean previousHit;
    private double lastInput;
    private double lastX, lastZ, lastYaw;
    private double lastGateTime;
    private double penalty;

    KartRace(Circuit track, boolean assisted, int lapsToRun, double record) {
        this.track = track;
        this.assisted = assisted;
        lapCount = lapsToRun;
        times = new double[lapCount];
        best = record;
    }

    boolean finished() { return laps == lapCount; }

    static double wrap(double angle) {
        while (angle > Math.PI) angle -= Math.PI * 2;
        while (angle < -Math.PI) angle += Math.PI * 2;
        return angle;
    }

    double upcomingTurn() {
        double look = Math.max(6, speed * 1.65);
        return wrap(track.ahead(nearest, look).yaw - track.points[nearest].yaw);
    }

    // A short-range steering suggestion. The driver must apply it manually.
    int suggestedSteer() {
        if (escapeDirection != 0) return escapeDirection;
        // Anticipate rotation already under way to prevent alternating corrections
        // while the driver is still reacting to the previous bar.
        Circuit.Point target = track.ahead(nearest, 7.5);
        double error = wrap(Math.atan2(target.x - x, z - target.z) - yaw - .23 * steering);
        return Math.abs(error) < 0.1 ? 0 : error > 0 ? 1 : -1;
    }

    boolean suggestedBrake() {
        return Math.abs(upcomingTurn()) > 1.35 && speed > 7.5;
    }

    private double assistance(double input) {
        // The driving school follows a lane chosen by the player. Braking still
        // matters: the wheels share the same lateral acceleration limit as manual.
        Circuit.Point goal = track.ahead(nearest, 3.5 + speed * 0.24);
        double dx = goal.edgeX(input * 1.5) - x;
        double dz = goal.edgeZ(input * 1.5) - z;
        double error = wrap(Math.atan2(dx, -dz) - yaw);
        return Math.max(-1, Math.min(1, error * 1.9));
    }

    void step(double input, boolean brake) {
        if (finished()) return;
        elapsed += STEP;
        impactCooldown -= STEP;
        impact = Math.max(0, impact - STEP * 2);
        if (input != lastInput && input != 0) previousHit = false;
        lastInput = input;
        if (escapeDirection != 0) {
            if (input != escapeDirection) return;
            escapeDirection = 0;
        }
        double command = assisted ? assistance(input) : input;
        steering += (command - steering) * 0.18;
        Circuit.Point road = track.points[nearest];
        double lateral = Math.abs(road.across(x, z));
        grass = lateral + 0.40 > Circuit.CURB;
        double top = grass ? 4.0 : assisted ? 9.0 : LIMIT;
        double acceleration = brake ? -12.0 : speed > top ? -8 : 4.6;
        speed = Math.max(1.8, Math.min(LIMIT, speed + STEP * acceleration));
        double turnRate = Math.min(2.1, GRIP / speed);
        yaw = wrap(yaw + steering * turnRate * STEP);

        double oldX = x, oldZ = z;
        x += Math.sin(yaw) * speed * STEP;
        z -= Math.cos(yaw) * speed * STEP;
        // The longest step is 0.10 m. It cannot cross even half the bounding
        // disc in one tick, including near the ends of short inner rail segments.
        if (lateral > Circuit.RAIL - RADIUS - 0.25) resolveWalls(road);
        nearest = track.nearest(x, z);
        wrongWay = Math.cos(track.points[nearest].yaw - yaw) < -0.25;
        checkGates(oldX, oldZ);
    }

    private void resolveWalls(Circuit.Point road) {
        boolean contact = false;
        double hardHit = 0;
        for (int pass = 0; pass < 6; pass++) {
            boolean corrected = false;
            for (Circuit.Rail wall : track.rails) {
                if (Math.abs(wall.x - x) > 2 || Math.abs(wall.z - z) > 2) continue;
                double f = wall.projection(x, z);
                double dx = x - wall.x - wall.dx * f;
                double dz = z - wall.z - wall.dz * f;
                double squared = dx * dx + dz * dz;
                if (squared >= RADIUS * RADIUS) continue;
                double d = Math.sqrt(squared);
                double nx = dx / d, nz = dz / d;
                double push = RADIUS + 0.001 - d;
                x += nx * push;
                z += nz * push;
                hardHit = Math.max(hardHit, nz * Math.cos(yaw) - nx * Math.sin(yaw));
                corrected = true;
                contact = true;
            }
            if (!corrected) break;
        }
        if (!contact) return;
        // Glance along the barrier, pointed slightly inwards to avoid a wall lock.
        double inward = road.across(x, z) > 0 ? -1 : 1;
        double tangent = road.yaw;
        if (Math.cos(tangent - yaw) < -0.25) {
            tangent += Math.PI;
            inward = -inward;
        }
        yaw = wrap(tangent + inward * 0.21);
        steering = 0;
        if (impactCooldown <= 0) {
            hits++;
            if (!assisted && previousHit && lastInput != inward) {
                speed = 0;
                escapeDirection = (int) inward;
            }
            previousHit = true;
            speed *= 0.72 - hardHit * 0.45;
            impact = 1;
            impactCooldown = 0.55;
        }
    }

    void recover() {
        if (finished()) return;
        x = lastX;
        z = lastZ;
        yaw = lastYaw;
        nearest = track.nearest(x, z);
        escapeDirection = 0;
        previousHit = false;
        impactCooldown = 0;
        impact = 0;
        elapsed += 2;
        penalty += 2;
        speed = 2;
        steering = 0;
        invalid = false;
        wrongWay = false;
    }

    private void checkGates(double oldX, double oldZ) {
        for (int i = 0; i < Circuit.GATES; i++) {
            Circuit.Point gate = track.gates[i];
            if (Math.abs(gate.across(x, z)) > Circuit.RAIL) continue;
            double from = gate.along(oldX, oldZ);
            double to = gate.along(x, z);
            if (from < 0 && to >= 0 && Math.cos(yaw - gate.yaw) > 0) {
                cross(i, STEP * to / (to - from));
            }
        }
    }

    private void cross(int gate, double remainder) {
        if (gate != nextGate % Circuit.GATES) {
            if (gate == 0 && nextGate > 1) invalid = true;
            return;
        }
        lastX = track.gates[gate].x;
        lastZ = track.gates[gate].z;
        lastYaw = track.gates[gate].yaw;
        split = elapsed - remainder - lastGateTime;
        lastGateTime = elapsed - remainder;
        invalid = false;
        if (gate != 0) {
            nextGate++;
            return;
        }
        double lap = elapsed - remainder;
        times[laps++] = lap;
        if (!assisted && penalty == 0 && (best <= 0 || lap < best)) best = lap;
        nextGate = 1;
        lastGateTime = 0;
        penalty = 0;
        elapsed = remainder;
    }
}
