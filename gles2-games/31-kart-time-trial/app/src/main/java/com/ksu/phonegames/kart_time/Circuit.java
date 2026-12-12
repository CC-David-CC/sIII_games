package com.ksu.phonegames.kart_time;

import java.util.ArrayList;
import java.util.List;

/** Meters. The road mesh, guardrails, timing lines and collision tests share these samples. */
final class Circuit {
    static final double ROAD = 2.2;
    static final double CURB = 2.55;
    static final double RAIL = 3.05;
    static final int GATES = 4;

    static final class Point {
        final double x, z, yaw, distance;
        final double rightX, rightZ, forwardX, forwardZ;

        Point(double x, double z, double yaw, double distance) {
            this.x = x;
            this.z = z;
            this.yaw = yaw;
            this.distance = distance;
            rightX = Math.cos(yaw);
            rightZ = Math.sin(yaw);
            forwardX = rightZ;
            forwardZ = -rightX;
        }

        double edgeX(double offset) { return x + offset * rightX; }
        double edgeZ(double offset) { return z + offset * rightZ; }
        double along(double px, double pz) { return (px - x) * forwardX + (pz - z) * forwardZ; }
        double across(double px, double pz) { return (px - x) * rightX + (pz - z) * rightZ; }
    }

    static final class Rail {
        final double x, z, dx, dz, lengthSquared;

        Rail(Point a, Point b, double side) {
            x = a.edgeX(side);
            z = a.edgeZ(side);
            dx = b.edgeX(side) - x;
            dz = b.edgeZ(side) - z;
            lengthSquared = dx * dx + dz * dz;
        }

        double projection(double px, double pz) {
            return Math.max(0, Math.min(1, ((px - x) * dx + (pz - z) * dz) / lengthSquared));
        }
    }

    final String name;
    final Point[] points;
    final Rail[] rails;
    final Point[] gates = new Point[GATES];
    final double length;
    final int goldSeconds;

    private Circuit(String name, Builder path, int goldSeconds) {
        this.name = name;
        this.goldSeconds = goldSeconds;
        Point end = path.last();
        if (Math.hypot(end.x, end.z) > 0.001 || Math.abs(end.yaw - 2 * Math.PI) > 0.001) {
            throw new IllegalArgumentException("Open circuit " + name);
        }
        length = end.distance;
        path.points.remove(path.points.size() - 1);
        points = path.points.toArray(new Point[0]);
        rails = new Rail[points.length * 2];
        for (int i = 0; i < points.length; i++) {
            Point next = points[(i + 1) % points.length];
            rails[2 * i] = new Rail(points[i], next, -RAIL);
            rails[2 * i + 1] = new Rail(points[i], next, RAIL);
        }
        for (int i = 0; i < GATES; i++) gates[i] = ahead(0, length * i / GATES);
    }

    int nearest(double x, double z) {
        int index = 0;
        double min = Double.MAX_VALUE;
        for (int i = 0; i < points.length; i++) {
            double dx = x - points[i].x;
            double dz = z - points[i].z;
            double d = dx * dx + dz * dz;
            if (d < min) {
                min = d;
                index = i;
            }
        }
        return index;
    }

    Point ahead(int index, double meters) {
        double target = (points[index].distance + meters) % length;
        int lo = 0, hi = points.length;
        while (lo + 1 < hi) {
            int mid = (lo + hi) / 2;
            if (points[mid].distance <= target) lo = mid;
            else hi = mid;
        }
        return points[lo];
    }

    static Circuit create(int index) {
        Builder b = new Builder();
        switch (index) {
            case 0:
                b.line(16).bend(11, 180).line(32).bend(11, 180).line(16);
                return new Circuit("Harbor Oval", b, 13);
            case 1:
                b.line(22).bend(5, 180).line(14).bend(8, -60).bend(8, 60);
                b.line(10).bend(9, 180).line(b.last().z);
                return new Circuit("Canyon Hairpin", b, 13);
            case 2:
                b.line(12).bend(11, -45).bend(11, 45).line(8).bend(13, 180);
                b.bend(7, 60).bend(7, -60).line(32);
                b.bend(b.last().x / 2, 180).line(b.last().z);
                return new Circuit("Forest Sweep", b, 16);
            default: throw new IllegalArgumentException("Unknown circuit");
        }
    }

    private static final class Builder {
        final List<Point> points = new ArrayList<>();
        Builder() { points.add(new Point(0, 0, 0, 0)); }
        Point last() { return points.get(points.size() - 1); }

        Builder line(double meters) {
            Point start = last();
            int steps = (int) Math.ceil(meters / 0.65);
            for (int i = 1; i <= steps; i++) {
                double d = meters * i / steps;
                points.add(new Point(start.x + d * start.forwardX, start.z + d * start.forwardZ,
                        start.yaw, start.distance + d));
            }
            return this;
        }

        Builder bend(double radius, double degrees) {
            Point start = last();
            double angle = Math.toRadians(degrees);
            double arc = radius * Math.abs(angle);
            double signedRadius = Math.copySign(radius, angle);
            int steps = (int) Math.ceil(arc / 0.55);
            for (int i = 1; i <= steps; i++) {
                double yaw = start.yaw + angle * i / steps;
                double x = start.x + signedRadius * (start.rightX - Math.cos(yaw));
                double z = start.z + signedRadius * (start.rightZ - Math.sin(yaw));
                points.add(new Point(x, z, yaw, start.distance + arc * i / steps));
            }
            return this;
        }
    }
}
