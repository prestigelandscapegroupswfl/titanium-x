import com.nuvio.tv.ui.screens.games.CoverMatcher;
import java.util.*;
class CoverMatcherTest {
 static void eq(Object a,Object b){if(!Objects.equals(a,b))throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){
  List<String> names=Arrays.asList("Contra (Europe).png","Contra (USA).png","Mike Tyson's Punch-Out!! (USA).png","Super Mario Bros. 2 (USA).png");
  eq(CoverMatcher.find("Contra.nes",names),"Contra (USA).png");
  eq(CoverMatcher.find("Contra (Europe).nes",names),"Contra (Europe).png");
  eq(CoverMatcher.find("Mike Tyson's Punch-Out!!.nes",names),"Mike Tyson's Punch-Out!! (USA).png");
  eq(CoverMatcher.find("Super Mario Bros. 3.nes",names),null);
  eq(CoverMatcher.find("Contra Force.nes",names),null);
  eq(CoverMatcher.find("[unknown].nes",names),null);
  eq(CoverMatcher.normalized("Pokémon (USA) [!].gba"),"pokemon");
  System.out.println("7 conservative artwork-matching checks passed");
 }
}
