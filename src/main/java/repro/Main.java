package repro;

import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;

/**
 * Starts an embedded Tomcat 11 on the webapp of this project and GETs each page once. A page passes when it renders
 * (HTTP 200); it fails with "Component ID ... has already been found in the view" on Mojarra 4.1.22.
 */
public class Main {

    private static final List<String> PAGES = List.of(
            "siblings.xhtml",           // the bug: two sibling inner c:forEach including the same file
            "siblings-outermost.xhtml", // control: same two loops, not nested in an outer c:forEach
            "siblings-distinct.xhtml"); // control: same nesting, each loop includes its own file

    public static void main(String[] args) throws Exception {
        Logger.getLogger("").setLevel(Level.WARNING);
        Tomcat tomcat = new Tomcat();
        tomcat.setPort(0);
        tomcat.setBaseDir(new File("build/tomcat").getAbsolutePath());
        tomcat.getConnector();
        Context ctx = tomcat.addWebapp("", new File("src/main/webapp").getAbsolutePath());
        ctx.addApplicationListener("org.jboss.weld.environment.servlet.Listener");
        tomcat.start();

        int port = tomcat.getConnector().getLocalPort();
        HttpClient http = HttpClient.newHttpClient();
        boolean failed = false;

        System.out.println("Mojarra " + System.getProperty("faces.version"));
        for (String page : PAGES) {
            HttpResponse<String> response = http.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/" + page)).build(),
                    HttpResponse.BodyHandlers.ofString());
            String body = response.body();
            boolean duplicate = body.contains("has already been found in the view");
            String verdict = response.statusCode() == 200 && !duplicate ? "PASS" : "FAIL";
            failed |= verdict.equals("FAIL");
            System.out.printf("  %-26s HTTP %d  %s%n", page, response.statusCode(), verdict);
            if (duplicate) {
                int at = body.indexOf("Component ID");
                System.out.println("    " + body.substring(at, body.indexOf("view.", at) + 5));
            }
        }

        tomcat.stop();
        tomcat.destroy();
        System.exit(failed ? 1 : 0);
    }
}
