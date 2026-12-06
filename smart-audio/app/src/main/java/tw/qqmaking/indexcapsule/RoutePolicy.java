package tw.qqmaking.indexcapsule;
/** Pure policy for optional secondary-network routing. */
final class RoutePolicy {
 static boolean secondary(boolean fast,boolean enabled,boolean defaultSafe,boolean validated,boolean accessible,boolean metered,boolean consent,boolean systemAllows,boolean backgroundRestricted){
  return fast&&enabled&&defaultSafe&&validated&&accessible&&!backgroundRestricted&&(!metered||(consent&&systemAllows));
 }
}
