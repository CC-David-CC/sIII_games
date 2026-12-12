package com.ksu.phonegames.keeper41;

/** Authored maps and hints. No solution tape is shipped in the APK. */
final class Tower {
    static final int COUNT=12;
    private static final String[] FLOORS={
        "tower1 1 Clock Room\n"+
        "########\n"+
        "##...###\n"+
        "##.#..##\n"+
        "##...###\n"+
        "##@#####\n"+
        "########\n"+
        "--\n"+
        "winch W Hoist 2,1 45 210\n"+
        "lift X Lift 5,2 W",

        "tower1 2 Someone at the Door\n"+
        "#########\n"+
        "##...#..#\n"+
        "#@......#\n"+
        "#.##.#..#\n"+
        "#########\n"+
        "--\n"+
        "plate P Brass_plate 1,3\n"+
        "shutter S East_shutter 4,2 5,2 P\n"+
        "winch W Hoist 7,2 1 1\n"+
        "lift X Lift 4,1 W",

        "tower1 3 The Long Cable\n"+
        "#########\n"+
        "#.....###\n"+
        "#.###...#\n"+
        "#.@####.#\n"+
        "##.##...#\n"+
        "##.##.###\n"+
        "#########\n"+
        "--\n"+
        "plate P Dock_plate 2,5\n"+
        "shutter S Far_shutter 5,2 6,2 P\n"+
        "lift X Lift 5,5 P",

        "tower1 4 Two Bells\n"+
        "#########\n"+
        "#..#.#..#\n"+
        "#..#.#..#\n"+
        "##.....##\n"+
        "####@####\n"+
        "#########\n"+
        "--\n"+
        "winch W West_bell 1,2 1 1\n"+
        "plate P East_bell 7,2\n"+
        "relay R Chime 3,2 60 W P\n"+
        "lift X Lift 4,1 R",

        "tower1 5 Low Water\n"+
        "#########\n"+
        "#.....###\n"+
        "#.###...#\n"+
        "#.#@###.#\n"+
        "#...###.#\n"+
        "###...###\n"+
        "#########\n"+
        "--\n"+
        "winch W Sluice 7,3 1 1\n"+
        "tide T Tide_gate 1,2 1,1 300 90 120\n"+
        "shutter S Jetty 3,5 4,5 W\n"+
        "lift X Lift 5,5 W",

        "tower1 6 Borrowed Hands\n"+
        "#########\n"+
        "#....##.#\n"+
        "#.##.##.#\n"+
        "#....@..#\n"+
        "###.##.##\n"+
        "###....##\n"+
        "#########\n"+
        "--\n"+
        "winch A Ratchet 1,1 45 0\n"+
        "shutter S Brass_hatch 5,3 6,3 A\n"+
        "plate B Cargo_plate 7,1\n"+
        "shutter H Cargo_hatch 4,5 5,5 B\n"+
        "lift X Lift 6,5 B",

        "tower1 7 Split Stair\n"+
        "#########\n"+
        "##......#\n"+
        "##.####.#\n"+
        "##.####.#\n"+
        "##.####.#\n"+
        "##..@...#\n"+
        "##.###.##\n"+
        "#########\n"+
        "--\n"+
        "plate P Lift_plate 2,6\n"+
        "winch W West_drum 2,5 45 110\n"+
        "plate B East_plate 6,6\n"+
        "tide T West_tide 2,4 2,3 300 90 120\n"+
        "shutter S West_stair 2,2 2,1 W\n"+
        "shutter E East_stair 7,3 7,2 B\n"+
        "lift X Lift 3,1 P",

        "tower1 8 The Dry Dock\n"+
        "#########\n"+
        "##.######\n"+
        "##.###..#\n"+
        "#@......#\n"+
        "#.####.##\n"+
        "#..###..#\n"+
        "#########\n"+
        "--\n"+
        "plate P Dock_plate 2,1\n"+
        "shutter S Dock_gate 3,3 4,3 P\n"+
        "winch A Ratchet 7,2 30 0\n"+
        "shutter H Hoist_gate 6,3 6,4 A\n"+
        "plate B Dry_plate 6,5\n"+
        "shutter J Pier_gate 1,3 1,4 B\n"+
        "lift X Lift 1,5 B",

        "tower1 9 Counterweight\n"+
        "#########\n"+
        "#...###.#\n"+
        "###...#.#\n"+
        "#.###.#.#\n"+
        "#@....#.#\n"+
        "#####...#\n"+
        "#########\n"+
        "--\n"+
        "winch W Drum 1,1 60 225\n"+
        "plate P Counterweight 7,5\n"+
        "relay R Catch 6,4 45 W P\n"+
        "lift X Lift 2,4 R",

        "tower1 10 Three Voices\n"+
        "#########\n"+
        "#..#.#..#\n"+
        "#.#...#.#\n"+
        "#.......#\n"+
        "###.@.###\n"+
        "####.####\n"+
        "###...###\n"+
        "#########\n"+
        "--\n"+
        "plate A Port 1,1\n"+
        "winch B Starboard 7,1 1 1\n"+
        "plate C Aft 4,6\n"+
        "relay R Harmony 3,1 90 A B C\n"+
        "shutter S Choir_door 4,2 4,1 R\n"+
        "lift X Lift 4,1 R",

        "tower1 11 The Missing Minute\n"+
        "#########\n"+
        "#..#.#..#\n"+
        "##.#.#.##\n"+
        "##..@..##\n"+
        "###...###\n"+
        "##..#..##\n"+
        "##.###..#\n"+
        "#########\n"+
        "--\n"+
        "plate P Starter 2,6\n"+
        "shutter F First 6,5 6,6 P\n"+
        "winch C South 7,6 1 1\n"+
        "shutter G Second 6,3 6,2 C\n"+
        "plate B North 7,1\n"+
        "shutter H Third 2,3 2,2 B\n"+
        "winch A West 1,1 1 1\n"+
        "lift X Lift 4,1 A B C",

        "tower1 12 First Light\n"+
        "#########\n"+
        "##.#.#..#\n"+
        "#....##.#\n"+
        "####....#\n"+
        "###.@.###\n"+
        "#...#.###\n"+
        "####....#\n"+
        "#########\n"+
        "--\n"+
        "tide T Tide_clock 6,3 7,3 600 150 210\n"+
        "plate B Float 7,2\n"+
        "shutter S Upper_gate 3,2 2,2 B\n"+
        "plate A Lens_A 1,2\n"+
        "plate P Starter 1,5\n"+
        "shutter H Lower_gate 5,4 5,5 P\n"+
        "plate C Lens_C 7,6\n"+
        "plate D Focus 4,2\n"+
        "relay R Convergence 3,1 90 A B C D\n"+
        "beacon X Beacon 4,1 R",

    };
    private static final String[][] HINTS={
        {
            "The winch runs the lift.",
            "Fill the drum. Its glow fades when you leave.",
            "Tap W, let it fill, then tap X within 5 s."
        },
        {
            "The plate opens the shutter.",
            "Save a walk to the winch, even if blocked.",
            "Echo → W. You → P, then X once it turns."
        },
        {
            "One cable supplies both machines.",
            "Stay on P. Wait keeps your feet in place.",
            "Record P only. Rewind and walk to X."
        },
        {
            "The ring needs both lights at once.",
            "Fill the ring for 2 s and it stays locked.",
            "Echo → W. You → P, wait for R, then X."
        },
        {
            "The float follows the clock.",
            "Give an order now. The walk resumes at low tide.",
            "Echo → W. You → X. Let both wait."
        },
        {
            "A has teeth. It locks at full charge.",
            "Give the same keeper a second job once A locks.",
            "Record A, then B at 5 s. Rewind and tap X."
        },
        {
            "Either staircase reaches the lift powered by P.",
            "Leave W near low tide, or use B and climb east.",
            "Echo → P. You → W, then X at 5 s."
        },
        {
            "The second order interrupts the first.",
            "Open S before the echo changes jobs. Review to repair.",
            "Record A then B at 8 s. You → P now, X at 12 s."
        },
        {
            "The drum loses charge after you leave.",
            "Reach P and hold until R clicks. W lasts 7.5 s.",
            "Tap W, then P once full. Tap X after R locks."
        },
        {
            "Three distant lights feed a single ring.",
            "Hold all three for 3 s to lock the ring.",
            "Echoes → A and B. You → C until R locks, then X."
        },
        {
            "Follow the openers from P to C to B to A.",
            "Save all three blocked orders. You start the chain.",
            "Echoes → A, B, C. You → P then X after C crosses."
        },
        {
            "Hold A, B, C and D together for 3 s.",
            "B opens A. Stand on P until C passes, then use D.",
            "Echoes → A, B, C. You → P, D at 5 s, X at 20 s."
        },
    };
    /** Read-only prompts for the two introductory rooms. Never alters an order. */
    static final class Guide {
        int target=-1;
        boolean keep;
        private String point(int node,String caption){target=node;return caption;}
        private boolean needsDoor(Room room,Loop.Actor a,int cell){
            int from=a.step>0?a.to:a.cell;
            while(from!=cell){
                int next=room.next(from,cell);
                if(next<0||next==from)return false;
                if(room.door(from,next)>=0)return true;
                from=next;
            }
            return false;
        }
        String prompt(Session s){
            Room room=s.room;
            Loop live=s.world;
            target=-1;keep=false;
            if(live.won)return "Lift powered!";
            if(live.timeout)return s.unfinished();
            int winch=room.index("W"),lift=room.at[room.exit];
            if(room.floor==1){
                if(live.power[winch])return point(lift,"Tap lift X before the power fades.");
                if(live.occupied[winch])return "Stay until the gold ring fills.";
                return point(winch,"Tap the winch W to power the lift.");
            }
            int plate=room.index("P");
            if((live.workers[winch]&~1)!=0)return point(lift,"Your echo powers the lift. Tap X.");
            boolean muted=false;
            for(int i=1;i<4;i++){
                Tape t=s.tapes[i];
                if(t==null||t.size==0||t.job[t.size-1]!=winch)continue;
                if(s.muted[i]){muted=true;continue;}
                Loop.Actor echo=live.actors[i];
                if(!needsDoor(room,echo,room.nodes[winch].cell))
                    return "Your echo is through. Watch W.";
                if(live.power[plate])return "Stay on P until your echo crosses.";
                if(echo.blocked>=0)return point(plate,"Step on P to let your echo through.");
                return point(plate,"Tap plate P. Your echo will walk to W.");
            }
            Loop.Actor first=live.actors[0];
            if(first.job==winch){
                if(first.blocked>=0||live.occupied[winch]){
                    keep=true;
                    return "Save that walk with Keep & rewind.";
                }
                return "Follow the gold path to the shutter.";
            }
            if(muted)return "Enable your winch echo in Tapes.";
            return point(winch,"Tap winch W across the shutter.");
        }
    }
    static String hint(int floor,int level){return HINTS[floor-1][level-1];}
    static Room room(int floor){
        if(floor<1||floor>COUNT)throw new IllegalArgumentException("Unknown floor "+floor);
        return Room.parse(FLOORS[floor-1]);
    }
}
