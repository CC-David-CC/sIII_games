package com.ksu.phonegames.the_lantern_map;

/** The saved bookmark is a small, validated state machine. Each ending earns a stamp. */
public final class Story {
    public static final int MAP = -1, FIND = 0, CHOOSE = 1, SONG = 2, BUILD = 3, END = 4;
    public static final int MISS = 0, FOUND = 1, TURN = 2, NOTE = 3, MAKE = 4, FINISH = 5;
    private static final String[] MUSIC = {"021", "102", "1220", "2012", "00212", "21001"};
    private static final int[][] SPOTS = {{67,247, 282,161, 230,370},
        {226,142, 76,304, 295,380}, {277,282, 63,150, 158,353}};
    private int book = -1, page = MAP, found, path = -1, step, stamps;

    public int book() {return book;}
    public int page() {return page;}
    public int found() {return found;}
    public int ending() {return path;}
    public int step() {return step;}
    public int stamps() {return stamps;}
    public boolean stamped(int i) {return i >= 0 && i < 6 && (stamps & 1 << i) != 0;}
    public int x(int i) {return SPOTS[book][2*i];}
    public int y(int i) {return SPOTS[book][2*i+1];}
    public int length() {return path < 0 ? 0 : MUSIC[path].length();}
    public int note(int i) {return MUSIC[path].charAt(i)-'0';}

    public void map() {
        page = MAP;
        book = path = -1;
        step = found = 0;
    }

    public boolean open(int b) {
        if (b < 0 || b >= SPOTS.length) return false;
        map();
        page = FIND;
        book = b;
        return true;
    }

    /** Slot refers to the current page's picture, path, instrument, or next piece. */
    public int tap(int slot) {
        if (slot < 0 || slot > 2) return MISS;
        switch (page) {
            case FIND:
                if ((found & 1 << slot) != 0) return MISS;
                found |= 1 << slot;
                if (found != 7) return FOUND;
                break;
            case CHOOSE:
                if (slot > 1) return MISS;
                path = 2*book + slot;
                break;
            case SONG:
                if (slot != note(step)) return MISS;
                if (++step < length()) return NOTE;
                break;
            case BUILD:
                if (slot != step) return MISS;
                if (++step < 3) return MAKE;
                stamps |= 1 << path;
                break;
            default: return MISS;
        }
        step = 0;
        page++;
        return page == END ? FINISH : TURN;
    }

    public void revisit() {
        if (page != END) return;
        page = CHOOSE;
        path = -1;
    }

    public String encode() {
        return "1," + book + "," + page + "," + found + "," + path + "," + step + "," + stamps;
    }

    public static Story load(String text) {
        Story s = new Story();
        if (text == null || text.length() > 32) return s;
        String[] f = text.split(",", -1);
        if (f.length != 7 || !f[0].equals("1")) return s;
        try {
            s.stamps = Integer.parseInt(f[6]);
            if (s.stamps < 0 || s.stamps > 63) return new Story();
            int b = Integer.parseInt(f[1]), p = Integer.parseInt(f[2]);
            int mask = Integer.parseInt(f[3]), r = Integer.parseInt(f[4]), k = Integer.parseInt(f[5]);
            if (b < 0 || b > 2 || p < FIND || p > END || k < 0) return s;
            if (p == FIND ? mask < 0 || mask >= 7 : mask != 7) return s;
            if (p < SONG ? r != -1 : r < 0 || r/2 != b) return s;
            if (k >= (p == SONG ? MUSIC[r].length() : p == BUILD ? 3 : 1)) return s;
            if (p == END && !s.stamped(r)) return s;
            s.book = b;
            s.page = p;
            s.found = mask;
            s.path = r;
            s.step = k;
        } catch (NumberFormatException ignored) {
            s.map();
        }
        return s;
    }
}
