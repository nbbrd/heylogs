package nbbrd.heylogs.spi;

import java.io.IOException;
import lombok.NonNull;
import nbbrd.io.http.HttpClient;

@FunctionalInterface
public interface MessageFetcher {

    /**
     * Return the title of a forge issue
     * @param client the HTTP client to use for fetching the message
     * @param link the issue link
     * @return the title
     * @throws IOException if something goes wrong
     */
    @Deprecated
    @NonNull String fetchMessage(@NonNull HttpClient client, @NonNull ForgeLink link) throws IOException;

    /**
     * Fetch a message and the link to use for it.
     * @param client the HTTP client to use for fetching the message
     * @param link the issue link
     * @return the fetched message and its link
     * @throws IOException if something goes wrong
     */
    @NonNull default Result fetch(@NonNull HttpClient client, @NonNull ForgeLink link) throws IOException {
        return new Result(fetchMessage(client, link), link);
    }

    @lombok.Value
    class Result {
        @NonNull String message;

        @NonNull ForgeLink link;
    }
}
