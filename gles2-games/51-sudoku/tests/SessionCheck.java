import com.ksu.phonegames.sudoku.*;
import java.util.*;
import java.nio.file.*;

public final class SessionCheck {
    public static void main(String[] args)throws Exception {
        List<String> rows=Files.readAllLines(Path.of("app/src/main/res/raw/puzzles.txt"));
        Random rng=new Random(510);
        for(int id:new int[]{0,89,90,179,180,269}){
            Puzzle p=new Puzzle(id,rows.get(id));
            Board b=new Board(p);
            int i=b.selected,n=p.size,other=-1;
            for(int j=0;j<n*n;j++)if(i!=j && p.peers(i,j)&&p.given(j)<0)other=j;
            assert other!=-1;
            assert b.play(i,Board.NOTE) && b.notes(i)==1;
            assert b.play(other,0) && b.value(other)==0 && b.notes(i)==0;
            assert b.undo() && b.notes(i)==1 && b.redo();
            assert b.undo() && b.play(i,Board.ERASE) && !b.canRedo();
            for(int j=0;j<n*n;j++) if(p.peers(i,j) && p.given(j)>=0) {
                assert b.play(i,p.given(j));
                assert b.conflict(i)&&b.conflict(j)&&b.wrong(i)&&!b.wrong(j);
                assert b.firstWrong()==i && b.hint().digit==-1;
                assert b.play(i,Board.ERASE);break;
            }
            assert b.play(i,Board.FILL);
            for(int j=0;j<n*n;j++)if(p.given(j)<0)assert b.notes(j)==b.options(j);
            assert b.play(i,n-1) && b.undo();
            b.pencil=b.zoom=true;b.elapsedMs=1345678;b.usedHelp();
            byte[] bytes=b.encode();
            Board restored=Board.restore(p,bytes);
            assert restored!=null && restored.canRedo() && restored.assists()==1;
            assert Arrays.equals(bytes,restored.encode());
            assert Board.restore(new Puzzle(id^1,rows.get(id^1)),bytes)==null;
            for(int j=0;j<bytes.length;j++){
                bytes[j]^=4;
                assert Board.restore(p,bytes)==null;
                bytes[j]^=4;
                assert Board.restore(p,Arrays.copyOf(bytes,j))==null;
            }
            for(int j=0;j<2500;j++){
                int cell=rng.nextInt(n*n);
                if(j%11==0)b.undo();
                else if(j%13==0)b.redo();
                else b.play(cell,new int[]{rng.nextInt(n),16+rng.nextInt(n),32,33}[rng.nextInt(4)]);
                if(j%113==0){
                    byte[] state=b.encode();
                    b=Board.restore(p,state);
                    assert Arrays.equals(state,b.encode());
                    for(int k=0;k<n*n;k++)assert p.given(k)<0||p.given(k)==b.value(k);
                }
            }
            b=new Board(p);
            for(int k=0;k<720;k++)assert b.play(i,16+n-1);
            b=Board.restore(p,b.encode());
            int undos=0;while(b.undo())undos++;
            assert undos==512;
            int redos=0;while(b.redo())redos++;
            assert redos==512;
            assert !b.play(-1,0) && !b.play(n*n,0) && !b.play(i,-1);
        }
        System.out.println("15,000 randomized actions, clues, conflicts, note pruning, 512-step history and damaged saves passed");
    }
}
