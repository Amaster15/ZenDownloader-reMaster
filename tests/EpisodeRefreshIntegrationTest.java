import nobility.downloader.core.*;
import nobility.downloader.core.entities.*;
import nobility.downloader.core.entities.data.SeriesIdentity;
import nobility.downloader.core.scraper.*;
import java.net.*;
import java.io.*;
import javax.net.ssl.HttpsURLConnection;
import java.security.cert.Certificate;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;

/** Exercise real fetch/parse/cache/database flow with deterministic HTTPS responses. */
public class EpisodeRefreshIntegrationTest {
 static volatile String html;
 static final List<String> queries = new CopyOnWriteArrayList<>();
 static String page(int n) {
  var s = new StringBuilder("<div id='episodeList'>");
  for(int i=1;i<=n;i++) s.append("<a class='dark-episode-item' href='/beerus-episode-").append(i).append("'>Season 1 Episode ").append(i).append(" English Dubbed</a>");
  return s.append("</div>").toString();
 }
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 public static void main(String[] args)throws Exception {
  URL.setURLStreamHandlerFactory(protocol -> protocol.equals("https") ? new URLStreamHandler(){
   protected URLConnection openConnection(URL url){return new HttpsURLConnection(url){
    public InputStream getInputStream(){ queries.add(url.getQuery()); return new ByteArrayInputStream(html.getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
    public void connect(){} public void disconnect(){} public boolean usingProxy(){return false;}
    public String getCipherSuite(){return "fixture";} public Certificate[] getLocalCertificates(){return null;} public Certificate[] getServerCertificates(){return null;}
   };}
  } : null);
  BoxHelper.Companion.init();
  var series=new Series();series.setSlug("anime/beerus");series.setName("Beerus");series.setIdentity(SeriesIdentity.NEW.getType());
  BoxHelper.Companion.addSeries(series,SeriesIdentity.NEW);
  series.updateEpisodes(List.of(new Episode("Season 1 Episode 1 English Dubbed","beerus-episode-1",series.getSlug())));
  long id=series.getEpisodes().get(0).getId();
  var show=new WatchCatalog.Show("Beerus","https://www.wcoflix.tv/anime/beerus/?season=1&lang=dub",WatchCatalog.Provider.WCO);
  html=page(2);
  var listing=QualityProbe.<WatchCatalog.Listing>await(c->WatchCatalog.INSTANCE.episodes(show,c));
  check(listing.getEntries().size()==2,"Full refresh missing episode");
  var saved=BoxHelper.Companion.seriesForSlug(series.getSlug());
  check(saved.episodeForSlug("beerus-episode-2")!=null,"Download list missing new Watch episode");
  check(saved.episodeForSlug("beerus-episode-1").getId()==id,"Queued ID changed");
  check(queries.stream().allMatch(q->q.equals("season=all")),"Season filter was not expanded");
  var variant=new WatchCatalog.Show("Beerus","https://wcoflix.tv/anime/beerus",WatchCatalog.Provider.WCO);
  check(WatchCatalog.INSTANCE.cached(variant).getEntries().size()==2,"URL variants use stale separate caches");
  html="<h1>Provider unavailable</h1>";
  try{QualityProbe.await(c->WatchCatalog.INSTANCE.episodes(show,c));throw new AssertionError("Empty list accepted");}catch(ExecutionException expected){}
  check(WatchCatalog.INSTANCE.cached(show).getEntries().size()==2,"Failed refresh erased cache");
  check(BoxHelper.Companion.seriesForSlug(series.getSlug()).getEpisodesSize()==2,"Failed refresh erased download list");
  html=page(3);
  var pool=Executors.newFixedThreadPool(6);
  try{
   var tasks=new ArrayList<Future<?>>();
   for(int i=0;i<12;i++)tasks.add(pool.submit(()->{try{QualityProbe.await(c->WatchCatalog.INSTANCE.episodes(show,c));}catch(Exception e){throw new RuntimeException(e);}}));
   for(var task:tasks)task.get(30,TimeUnit.SECONDS);
  }finally{pool.shutdownNow();}
  check(WatchCatalog.INSTANCE.cached(variant).getEntries().size()==3,"Concurrent refresh corrupted cache");
  check(BoxHelper.Companion.seriesForSlug(series.getSlug()).getEpisodesSize()==3,"Concurrent refresh duplicated episodes");
  try(var files=Files.list(Path.of(System.getProperty("user.home"),".zen_database/my_data/watch-cache"))){check(files.noneMatch(p->p.toString().endsWith(".tmp")),"Temporary cache file leaked");}
  html = "<div id='episodeList'><a class='dark-episode-item' href='/beerus-episode-4'>Season 1 Episode 4 English Dubbed</a></div>";
  var current = BoxHelper.Companion.seriesForSlug(series.getSlug());
  var updates = QualityProbe.<Resource<nobility.downloader.core.scraper.data.NewEpisodes>>await(c -> SeriesUpdater.INSTANCE.getNewEpisodesAlwaysSuccess(current, null, c));
  check(updates.getData()!=null && updates.getData().getNewEpisodes().size()==1,"Legacy updater missed a new episode in a shorter list");
  var strictUpdates = QualityProbe.<Resource<nobility.downloader.core.scraper.data.NewEpisodes>>await(c -> SeriesUpdater.INSTANCE.getNewEpisodes(current, null, c));
  check(strictUpdates.getData()!=null && strictUpdates.getData().getNewEpisodes().size()==1,"Legacy strict updater still uses count comparison");
  check(queries.stream().allMatch(q->q.equals("season=all")),"Legacy refresh missed all-season query");
  var apothecary = new Series();
  apothecary.setSlug("anime/the-apothecary-diaries");apothecary.setName("The Apothecary Diaries");apothecary.setIdentity(SeriesIdentity.NEW.getType());
  BoxHelper.Companion.addSeries(apothecary,SeriesIdentity.NEW);
  apothecary.updateEpisodes(List.of(new Episode("Season 2 Episode 24 English Dubbed","the-apothecary-diaries-season-2-episode-24-english-dubbed",apothecary.getSlug())));
  var markup=new StringBuilder("<div id='episodeList'>");
  for(int ep=6;ep>=1;ep--)markup.append("<a class='dark-episode-item' data-season='s3-0' data-lang='dub' href='/the-apothecary-diaries-season-3-episode-").append(ep).append("-english-dubbed'><span>Season 3 Episode ").append(ep).append(" English Dubbed</span><div class='item-right'><span class='badge fhd dl'>FullHD</span></div></a>");
  html=markup.append("</div>").toString();
  var apothecaryShow=new WatchCatalog.Show(apothecary.getName(),"https://www.wcoflix.tv/anime/the-apothecary-diaries/?season=all&lang=dub",WatchCatalog.Provider.WCO);
  var newSeason=QualityProbe.<WatchCatalog.Listing>await(c->WatchCatalog.INSTANCE.episodes(apothecaryShow,c));
  check(newSeason.getEntries().size()==6,"Season 3 missing from Watch");
  var refreshed=BoxHelper.Companion.seriesForSlug(apothecary.getSlug());
  for(int ep=1;ep<=6;ep++) {
   var entry=refreshed.episodeForSlug("the-apothecary-diaries-season-3-episode-"+ep+"-english-dubbed");
   check(entry!=null && entry.getName().equals("Season 3 Episode "+ep+" English Dubbed"),"Season 3 missing or badge included in download title");
  }
  check(refreshed.getEpisodesSize()==7,"Existing season erased");
  System.out.println("PASS: Apothecary season 3 live-markup regression, all six dubs synced to downloads, previous season preserved");
  System.out.println("PASS: both legacy new-episode checks detect additions in shorter lists");
  System.out.println("PASS: complete episode refresh, all seasons, shared URL cache, stable queued IDs, failure preservation, twelve concurrent refreshes");
  System.exit(0);
 }
}
