import nobility.downloader.core.scraper.video_download.HiAnimeFallback;
public class HiAnimePlayerConfigTest {
 public static void main(String[] args) throws Exception {
  String key="ExamplePublicPlayerConfigKey123";
  for(String declaration:new String[]{"let a=\""+key+"\",i=\"https://new.vidnest.fun\"", "let a=\""+key+"\",n=\"https://new.vidnest.fun\"", "const token = '"+key+"', endpoint = 'https://new.vidnest.fun'"}) {
   if(!key.equals(HiAnimeFallback.playerResponseKey(declaration))) throw new AssertionError("Variable rename broke parser");
   if(!"https://new.vidnest.fun".equals(HiAnimeFallback.playerConfig(declaration).getEndpoint())) throw new AssertionError("Legacy endpoint changed");
  }
  if(HiAnimeFallback.playerResponseKey("let a=\""+key+"\",n=\"https://wrong.example\"")!=null) throw new AssertionError("Unrelated config matched");
  var current=HiAnimeFallback.playerConfig("let token='"+key+"', endpoint='https://promox.vidnest.fun'");
  if(current==null || !current.getKey().equals(key) || !current.getEndpoint().equals("https://promox.vidnest.fun")) throw new AssertionError("Migrated endpoint missing");
  if(HiAnimeFallback.playerConfig("let a='"+key+"',b='https://promox.vidnest.fun.evil.example'")!=null) throw new AssertionError("Host suffix accepted");
  if(args.length>0 && HiAnimeFallback.playerResponseKey(java.nio.file.Files.readString(java.nio.file.Path.of(args[0])))==null) throw new AssertionError("Current player config missing");
  System.out.println("PASS: legacy and migrated endpoints, renamed declarations, whitespace, quotes, unrelated hosts and current fixture");
 }
}
