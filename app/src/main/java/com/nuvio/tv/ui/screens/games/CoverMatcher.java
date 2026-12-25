package com.nuvio.tv.ui.screens.games;
import java.text.Normalizer;
import java.util.*;

/** Conservative title matching: punctuation/region tags only, no fuzzy guesses. */
public final class CoverMatcher {
 private CoverMatcher() {}
 public static String normalized(String value) {
  String stem=value.replaceFirst("(?i)\\.(nes|sfc|smc|gb|gbc|gba|gen|md|bin|zip|7z|rom|png)$", "");
  stem=stem.replaceAll("\\([^)]*\\)|\\[[^]]*\\]", "");
  return Normalizer.normalize(stem,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
 }
 public static String find(String romName,List<String> names) {
  String exact=romName.replaceFirst("\\.[^.]+$", "")+".png";
  for(String name:names)if(name.equalsIgnoreCase(exact))return name;
  String title=normalized(romName);if(title.isEmpty())return null;
  List<String> candidates=new ArrayList<>();for(String name:names)if(normalized(name).equals(title))candidates.add(name);
  candidates.sort(Comparator.comparingInt(CoverMatcher::rank).thenComparing(s->s));
  return candidates.isEmpty()?null:candidates.get(0);
 }
 private static int rank(String s){String n=s.toLowerCase(Locale.ROOT);return n.matches(".*\\([^)]*\\busa\\b[^)]*\\).*" )?0:n.contains("(world")?1:n.contains("(europe")?2:3;}
}
