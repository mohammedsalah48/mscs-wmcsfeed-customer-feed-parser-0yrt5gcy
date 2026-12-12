package wmcs.feed.customer;

import com.wm.data.IData;
import com.wm.data.IDataCursor;
import com.wm.data.IDataFactory;
import com.wm.data.IDataUtil;

/**
 * The Integration Server Java service that Designer exposes as wmcs.feed.customer:parseCustomerFeed.
 * It reads the two pipeline variables the flow sets and writes the result back into the pipeline.
 *
 * Compiling this file needs the webMethods client jars (wm-isclient.jar) on the classpath; it is
 * shipped as source so it can be built against your own Integration Server version.
 */
public class ParseCustomerFeedService {

    public static final void parseCustomerFeed(IData pipeline) throws Exception {
        IDataCursor c = pipeline.getCursor();
        try {
            String content = IDataUtil.getString(c, "feedContent");
            if (content == null) {
                IDataUtil.put(c, "parseError", "feedContent was not set by the flow");
                return;
            }
            String json = FeedParser.parse(content);
            IDataUtil.put(c, "customerJson", json);
            IDataUtil.put(c, "acceptedCount", String.valueOf(countAccepted(json)));
            IDataUtil.put(c, "rejectedCount", String.valueOf(FeedParser.rejects.size()));
        } finally {
            c.destroy();
        }
    }

    private static int countAccepted(String json) {
        int at = json.indexOf("\"counts\":{\"accepted\":");
        if (at < 0) return 0;
        int start = at + "\"counts\":{\"accepted\":".length();
        int end = json.indexOf(',', start);
        try { return Integer.parseInt(json.substring(start, end)); } catch (RuntimeException e) { return 0; }
    }
}
