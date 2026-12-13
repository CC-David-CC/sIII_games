import com.ksu.phonegames.sudoku.*;
import java.nio.file.*;
import java.util.*;

/** Independent exact-cover counter. One constraint per cell or unit/digit pair. */
public final class BookCheck {
    static int n;
    static int[][] edges, choices;
    static boolean[] taken;
    static int[] row;
    static int count(String s) {
        n=(int)Math.sqrt(s.length());
        int h=n==16?4:2, w=n/h, m=n*n;
        edges=new int[n*m][4];
        choices=new int[4*m][n];
        taken=new boolean[4*m];
        row=new int[4*m];
        for(int i=0;i<m;i++) for(int d=0;d<n;d++){
            if(s.charAt(i)!='.' && s.charAt(i)!="0123456789ABCDEF".charAt(d))continue;
            int k=i*n+d, x=i%n,y=i/n, box=(y/h)*(n/w)+x/w;
            edges[k]=new int[]{i,m+y*n+d,2*m+x*n+d,3*m+box*n+d};
            for(int j:edges[k])choices[j][row[j]++]=k;
        }
        return search();
    }
    static boolean ok(int key) {
        for(int edge:edges[key])if(taken[edge])return false;
        return true;
    }
    static int search() {
        int best=-1,min=n+1;
        for(int e=0;e<row.length;e++)if(!taken[e]){
            int p=0;
            for(int k=0;k<row[e] && p<min;k++)if(ok(choices[e][k]))p++;
            if(p==0)return 0;
            if(p<min){min=p;best=e;}
            if(p==1)break;
        }
        if(best<0)return 1;
        int found=0;
        for(int k=0;k<row[best];k++) {
            int key=choices[best][k];
            if(!ok(key))continue;
            for(int e:edges[key])taken[e]=true;
            found+=search();
            for(int e:edges[key])taken[e]=false;
            if(found>=2)return 2;
        }
        return found;
    }

    public static void main(String[] args)throws Exception {
        List<String> rows=Files.readAllLines(Path.of("app/src/main/res/raw/puzzles.txt"));
        assert rows.size()==Puzzle.COUNT && new HashSet<>(rows).size()==Puzzle.COUNT;
        assert count(".".repeat(36))==2 && count("00"+".".repeat(34))==0;
        int total=0;
        for(int id=0;id<rows.size();id++) {
            String s=rows.get(id);
            assert count(s)==1 : id;
            Puzzle p=new Puzzle(id,s);
            Board b=new Board(p);
            assert p.box(p.cellInBox(n-1,n-1))==n-1;
            for(int i=0;i<n*n;i++){
                assert p.given(i)==Puzzle.SYMBOLS.indexOf(s.charAt(i));
                if(p.given(i)>=0)assert !b.play(i,Board.ERASE)&&!b.play(i,Board.NOTE);
            }
            for(int i=p.blanks;i>0;i--){
                Puzzle.Step step=b.hint();
                assert b.left()==i && !b.solved() && step!=null;
                assert step.digit==p.solution(step.cell);
                assert b.play(step.cell,step.digit);
                total++;
            }
            assert b.solved() && b.hint()==null && !b.play(0,Board.FILL);
            assert Board.restore(p,b.encode()).solved();
            assert b.undo() && !b.solved() && b.redo() && b.solved();
        }
        System.out.println(rows.size()+" distinct grids each have exactly one solution, "+total+" forced placements confirmed");
    }
}
