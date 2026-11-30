import nobility.downloader.core.*;
import nobility.downloader.core.driver.*;
import nobility.downloader.core.settings.Defaults;

/** Live, isolated-home test: closing one custom-browser session must not kill another. */
public class BrowserSessionIsolationTest {
 public static void main(String[] args) throws Exception {
  BoxHelper.Companion.init();
  Core.Companion.setErrorPrintStream(System.err);
  String browser=args.length>0?args[0]:"/usr/bin/chromium";
  String driver=BrowserDriverSetup.INSTANCE.setup(browser);
  BoxHelper.Companion.update(Defaults.CHROME_BROWSER_PATH,browser);
  BoxHelper.Companion.update(Defaults.CHROME_DRIVER_PATH,driver);
  var first=new DriverBaseImpl("",true,false);
  var second=new DriverBaseImpl("",true,false);
  try {
   QualityProbe.await(c->first.waitForSetup(c));
   QualityProbe.await(c->second.waitForSetup(c));
   second.getDriver().get("data:text/html,<title>Still running</title>");
   first.killDriver();
   Thread.sleep(1000); // Give an accidental asynchronous process-wide kill time to arrive.
   if(!second.getDriver().getTitle().equals("Still running"))throw new AssertionError("Other session closed");
   System.out.println("PASS: closing one custom-browser session leaves another responsive");
  } finally {first.killDriver();second.killDriver();}
  System.exit(0);
 }
}
