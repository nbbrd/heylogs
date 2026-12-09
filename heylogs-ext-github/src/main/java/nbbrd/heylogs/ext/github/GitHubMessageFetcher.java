package nbbrd.heylogs.ext.github;

import static nbbrd.heylogs.spi.URLExtractor.uriOf;
import static nbbrd.heylogs.spi.URLExtractor.urlOf;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.net.URL;
import lombok.NonNull;
import nbbrd.design.VisibleForTesting;
import nbbrd.heylogs.spi.ForgeLink;
import nbbrd.heylogs.spi.MessageFetcher;
import nbbrd.io.http.*;
import nbbrd.io.http.ext.ThrowingStatusException;
import nbbrd.io.http.urlconnection.UrlConnectionHttpClient;
import nbbrd.io.net.MediaType;

// https://docs.github.com/en/rest/issues/issues#get-an-issue
// https://docs.github.com/en/rest/pulls/pulls#get-a-pull-request
enum GitHubMessageFetcher implements MessageFetcher {
    ISSUE {
        @Override
        @NonNull URL buildApiUrl(@NonNull ForgeLink link, @NonNull URL apiBase) {
            if (link instanceof GitHubIssueLink) {
                GitHubIssueLink issueLink = (GitHubIssueLink) link;
                return urlOf(UriQueryBuilder.of(uriOf(apiBase))
                        .path("repos")
                        .path(issueLink.getOwner())
                        .path(issueLink.getRepo())
                        .path("issues")
                        .path(String.valueOf(issueLink.getIssueNumber()))
                        .toString());
            }
            throw new IllegalArgumentException(
                    "Unsupported link type: " + link.getClass().getName());
        }
    },
    REQUEST {
        @Override
        @NonNull URL buildApiUrl(@NonNull ForgeLink link, @NonNull URL apiBase) {
            if (link instanceof GitHubRequestLink) {
                GitHubRequestLink requestLink = (GitHubRequestLink) link;
                return urlOf(UriQueryBuilder.of(uriOf(apiBase))
                        .path("repos")
                        .path(requestLink.getOwner())
                        .path(requestLink.getRepo())
                        .path("pulls")
                        .path(String.valueOf(requestLink.getRequestNumber()))
                        .toString());
            }
            throw new IllegalArgumentException(
                    "Unsupported link type: " + link.getClass().getName());
        }
    };

    private static final URL GITHUB_API_BASE = urlOf("https://api.github.com");
    public static final MediaType JSON_TYPE = MediaType.parse("application/vnd.github+json");

    @Override
    public @NonNull String fetchMessage(@NonNull HttpClient client, @NonNull ForgeLink link) throws IOException {
        return fetch(client, link).getMessage();
    }

    @Override
    public @NonNull Result fetch(@NonNull HttpClient client, @NonNull ForgeLink link) throws IOException {
        HttpRequest request = HttpRequest.builder()
                .query(UrlConnectionHttpClient.toURI(buildApiUrl(link, GITHUB_API_BASE)))
                .method(HttpMethod.GET)
                .headers(HttpHeaders.builder().mediaType(JSON_TYPE).build())
                .build();
        try (HttpResponse response = client.send(request)) {
            return extractResult(response.getBodyAsString(), link);
        } catch (ThrowingStatusException ex) {
            throw new IOException("GitHub API returned HTTP " + ex.getResponseCode() + " for " + request.getQuery());
        }
    }

    @VisibleForTesting
    abstract @NonNull URL buildApiUrl(@NonNull ForgeLink link, @NonNull URL apiBase);

    @VisibleForTesting
    static @NonNull String extractTitle(@NonNull String json) throws IOException {
        try {
            JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
            if (!obj.has("title") || obj.get("title").isJsonNull()) {
                throw new IOException("Could not find 'title' field in GitHub API response");
            }
            return obj.get("title").getAsString();
        } catch (JsonSyntaxException ex) {
            throw new IOException("Invalid JSON response: " + ex.getMessage(), ex);
        }
    }

    private static @NonNull Result extractResult(@NonNull String json, @NonNull ForgeLink link) throws IOException {
        final JsonObject obj;
        try {
            obj = JsonParser.parseString(json).getAsJsonObject();
        } catch (JsonSyntaxException | IllegalStateException ex) {
            throw new IOException("Invalid JSON response: " + ex.getMessage(), ex);
        }

        if (!obj.has("title")
                || !obj.get("title").isJsonPrimitive()
                || !obj.getAsJsonPrimitive("title").isString()) {
            throw new IOException("Could not find 'title' field in GitHub API response");
        }
        if (!obj.has("html_url")
                || !obj.get("html_url").isJsonPrimitive()
                || !obj.getAsJsonPrimitive("html_url").isString()) {
            throw new IOException("Could not find 'html_url' field in GitHub API response");
        }

        String htmlUrl = obj.get("html_url").getAsString();
        try {
            URL url = urlOf(htmlUrl);
            GitHubProjectLink canonicalProject;
            try {
                canonicalProject = GitHubIssueLink.parse(url);
            } catch (IllegalArgumentException ignored) {
                canonicalProject = GitHubRequestLink.parse(url);
            }
            ForgeLink canonicalLink;
            if (link instanceof GitHubIssueLink) {
                canonicalLink = GitHubIssueLink.resolve(
                        canonicalProject.getProjectURL(), "#" + ((GitHubIssueLink) link).getIssueNumber());
            } else if (link instanceof GitHubRequestLink) {
                canonicalLink = GitHubRequestLink.resolve(
                        canonicalProject.getProjectURL(), "#" + ((GitHubRequestLink) link).getRequestNumber());
            } else {
                throw new IllegalArgumentException(
                        "Unsupported link type: " + link.getClass().getName());
            }
            return new Result(obj.get("title").getAsString(), canonicalLink);
        } catch (IllegalArgumentException ex) {
            throw new IOException("Invalid 'html_url' in GitHub API response: " + htmlUrl, ex);
        }
    }
}
