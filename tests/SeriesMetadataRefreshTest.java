import nobility.downloader.core.*;
import nobility.downloader.core.entities.*;
import java.util.List;
public class SeriesMetadataRefreshTest {
 public static void main(String[] args) {
  BoxHelper.Companion.init();
  var series=new Series();series.setSlug("anime/watch-test");series.setName("Watch test");series.setIdentity(4);
  BoxHelper.Companion.addSeries(series,nobility.downloader.core.entities.data.SeriesIdentity.NEW);
  series.updateEpisodes(List.of(new Episode("Episode 1","watch-test-episode-1","anime/watch-test")));
  long originalId = series.getEpisodes().get(0).getId();
  series.updateEpisodes(List.of(new Episode("Season 2 Episode 1","watch-test-episode-1","anime/watch-test")));
  var saved=BoxHelper.Companion.seriesForSlug("anime/watch-test");
  if(saved.getEpisodesSize()!=1 || !saved.getEpisodes().get(0).getName().equals("Season 2 Episode 1")) throw new AssertionError("Same-size season metadata refresh was lost");
  series.updateEpisodes(List.of());
  if(series.getEpisodesSize()!=1)throw new AssertionError("Empty refresh erased cached episodes");
  var show = new nobility.downloader.core.scraper.WatchCatalog.Show("Watch test", "https://wcoflix.tv/anime/watch-test", nobility.downloader.core.scraper.WatchCatalog.Provider.WCO);
  var listing = nobility.downloader.core.scraper.WatchCatalog.parseEpisodes("<div id='episodeList'><a class='dark-episode-item' href='/watch-test-episode-1'>Season 2 Episode 1</a><a class='dark-episode-item' href='/watch-test-episode-2'>Season 2 Episode 2</a></div>", show.getUrl(), show.getProvider());
  series.updateEpisodes(listing.stream().map(e -> nobility.downloader.core.scraper.WatchCatalog.INSTANCE.wcoEpisode(show, e)).toList());
  var refreshed = BoxHelper.Companion.seriesForSlug(series.getSlug());
  if(refreshed.getEpisodesSize()!=2 || refreshed.episodeForSlug("watch-test-episode-2")==null) throw new AssertionError("New Watch episode missing from download database");
  if(refreshed.getEpisodes().get(0).getId()!=originalId) throw new AssertionError("Refresh replaced existing episode ID");
  refreshed.updateEpisodes(List.of(new Episode("Season 2 Episode 3","watch-test-episode-3",series.getSlug())));
  var partial = BoxHelper.Companion.seriesForSlug(series.getSlug());
  if(partial.getEpisodesSize()!=3 || partial.episodeForSlug("watch-test-episode-3")==null) throw new AssertionError("Shortened response lost new or saved episodes");
  if(partial.episodeForSlug("watch-test-episode-1").getId()!=originalId) throw new AssertionError("Partial refresh changed queued episode identity");
  System.out.println("PASS: partial lists add new episodes and preserve queued IDs");
  System.out.println("PASS: new Watch episodes persist in the download database");
  System.out.println("PASS: same-count season metadata refresh persists; empty responses retain episodes");System.exit(0);
 }
}
