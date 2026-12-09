package nbbrd.heylogs.ext.github;

import static nbbrd.heylogs.spi.URLExtractor.urlOf;
import static org.assertj.core.api.Assertions.*;

import internal.heylogs.FlexmarkIO;
import java.io.IOException;
import java.net.URL;
import lombok.NonNull;
import nbbrd.heylogs.Config;
import nbbrd.heylogs.Heylogs;
import nbbrd.heylogs.TypeOfChange;
import nbbrd.heylogs.spi.ForgeLink;
import nbbrd.heylogs.spi.MessageFetcher;
import nbbrd.io.http.HttpClient;
import nbbrd.io.http.HttpHeaders;
import nbbrd.io.http.HttpRequest;
import nbbrd.io.http.HttpResponse;
import nbbrd.io.net.MediaType;
import org.junit.jupiter.api.Test;
import tests.heylogs.spi.PersistentResponse;

class GitHubMessageFetcherTest {

    @Test
    void testFetchIssueMessage() throws IOException {
        GitHubMessageFetcher fetcher = GitHubMessageFetcher.ISSUE;

        ForgeLink link = GitHubIssueLink.parse(urlOf("https://github.com/nbbrd/heylogs/issues/173"));

        HttpClient client = new HttpClient() {
            @Override
            public @NonNull String getDescription() {
                return "";
            }

            @Override
            public @NonNull HttpResponse send(@NonNull HttpRequest request) throws IOException {
                assertThat(request.getQuery()).hasToString("https://api.github.com/repos/nbbrd/heylogs/issues/173");
                return PersistentResponse.of(
                        MediaType.ANY_TYPE,
                        HttpHeaders.EMPTY,
                        "{\"id\":1,\"title\":\"Add check on GitHub Pull Request links\",\"html_url\":\"https://github.com/nbbrd/heylogs/issues/173\",\"state\":\"closed\"}");
            }
        };

        assertThat(fetcher.fetchMessage(client, link)).isEqualTo("Add check on GitHub Pull Request links");
    }

    @Test
    void testFetchRequestMessage() throws IOException {
        GitHubMessageFetcher fetcher = GitHubMessageFetcher.REQUEST;

        ForgeLink link = GitHubRequestLink.parse(urlOf("https://github.com/nbbrd/heylogs/pull/172"));

        HttpClient client = new HttpClient() {
            @Override
            public @NonNull String getDescription() {
                return "";
            }

            @Override
            public @NonNull HttpResponse send(@NonNull HttpRequest request) throws IOException {
                assertThat(request.getQuery()).hasToString("https://api.github.com/repos/nbbrd/heylogs/pulls/172");
                return PersistentResponse.of(
                        MediaType.ANY_TYPE,
                        HttpHeaders.EMPTY,
                        "{\"id\":1,\"title\":\"Fix issue with changelog parsing\",\"html_url\":\"https://github.com/nbbrd/heylogs/pull/172\",\"state\":\"closed\"}");
            }
        };

        assertThat(fetcher.fetchMessage(client, link)).isEqualTo("Fix issue with changelog parsing");
    }

    @Test
    void testFetchMessageWithEscapedTitle() throws IOException {
        GitHubMessageFetcher fetcher = GitHubMessageFetcher.ISSUE;

        ForgeLink link = GitHubIssueLink.parse(urlOf("https://github.com/nbbrd/heylogs/issues/173"));

        HttpClient client = new HttpClient() {
            @Override
            public @NonNull String getDescription() {
                return "";
            }

            @Override
            public @NonNull HttpResponse send(@NonNull HttpRequest request) throws IOException {
                return PersistentResponse.of(
                        MediaType.ANY_TYPE,
                        HttpHeaders.EMPTY,
                        "{\"title\":\"Fix \\\"quotes\\\" in title\",\"html_url\":\"https://github.com/nbbrd/heylogs/issues/173\"}");
            }
        };

        assertThat(fetcher.fetchMessage(client, link)).isEqualTo("Fix \"quotes\" in title");
    }

    @Test
    void testFetchMessagePropagatesHttpError() {
        GitHubMessageFetcher fetcher = GitHubMessageFetcher.ISSUE;

        ForgeLink link = GitHubIssueLink.parse(urlOf("https://github.com/nbbrd/heylogs/issues/173"));

        HttpClient client = new HttpClient() {
            @Override
            public @NonNull String getDescription() {
                return "";
            }

            @Override
            public @NonNull HttpResponse send(@NonNull HttpRequest request) throws IOException {
                throw new IOException("HTTP 404");
            }
        };

        assertThatIOException()
                .isThrownBy(() -> fetcher.fetchMessage(client, link))
                .withMessage("HTTP 404");
    }

    @Test
    void testFetchUsesCanonicalLink() throws IOException {
        ForgeLink link = GitHubIssueLink.parse(urlOf("https://github.com/jdemetra/jd3-main/issues/1"));
        HttpClient client = new HttpClient() {
            @Override
            public @NonNull String getDescription() {
                return "";
            }

            @Override
            public @NonNull HttpResponse send(@NonNull HttpRequest request) throws IOException {
                assertThat(request.getQuery()).hasToString("https://api.github.com/repos/jdemetra/jd3-main/issues/1");
                return PersistentResponse.of(
                        MediaType.ANY_TYPE,
                        HttpHeaders.EMPTY,
                        "{\"title\":\"Redirected issue\",\"html_url\":\"https://github.com/jdemetra/jdplus-main/pull/1\"}");
            }
        };

        MessageFetcher.Result result = GitHubMessageFetcher.ISSUE.fetch(client, link);
        assertThat(result.getMessage()).isEqualTo("Redirected issue");
        assertThat(result.getLink().toURL()).hasToString("https://github.com/jdemetra/jdplus-main/issues/1");
    }

    @Test
    void testFetchCommandUsesCanonicalLink() throws IOException {
        String changelog =
                "# Changelog\n\n## [Unreleased]\n\n[unreleased]: https://github.com/jdemetra/jd3-main/compare/v1...HEAD\n";
        HttpClient client = new HttpClient() {
            @Override
            public @NonNull String getDescription() {
                return "";
            }

            @Override
            public @NonNull HttpResponse send(@NonNull HttpRequest request) throws IOException {
                return PersistentResponse.of(
                        MediaType.ANY_TYPE,
                        HttpHeaders.EMPTY,
                        "{\"title\":\"Redirected issue\",\"html_url\":\"https://github.com/jdemetra/jdplus-main/pull/1\"}");
            }
        };
        Heylogs heylogs =
                Heylogs.builder().forge(new GitHub()).httpFactory(() -> client).build();
        com.vladsch.flexmark.util.ast.Document document = FlexmarkIO.newParser().parse(changelog);

        heylogs.fetch(document, TypeOfChange.ADDED, "#1", Config.DEFAULT);

        assertThat(FlexmarkIO.newFormatter().render(document))
                .contains("Redirected issue [#1](https://github.com/jdemetra/jdplus-main/issues/1)");
    }

    @Test
    void testExtractTitle() throws IOException {
        assertThat(GitHubMessageFetcher.extractTitle("{\"id\":1,\"title\":\"Hello World\",\"state\":\"open\"}"))
                .isEqualTo("Hello World");
    }

    @Test
    void testExtractTitleWithSpecialChars() throws IOException {
        assertThat(GitHubMessageFetcher.extractTitle("{\"title\":\"Fix \\\\path/separator\"}"))
                .isEqualTo("Fix \\path/separator");
    }

    @Test
    void testExtractTitleMissing() {
        assertThatIOException()
                .isThrownBy(() -> GitHubMessageFetcher.extractTitle("{\"id\":1,\"state\":\"open\"}"))
                .withMessageContaining("title");
    }

    @Test
    void testBuildApiUrlForIssue() {
        ForgeLink link = GitHubIssueLink.parse(urlOf("https://github.com/nbbrd/heylogs/issues/173"));

        assertThat(GitHubMessageFetcher.ISSUE.buildApiUrl(link, urlOf("https://api.github.com")))
                .hasToString("https://api.github.com/repos/nbbrd/heylogs/issues/173");
    }

    @Test
    void testBuildApiUrlForRequest() {
        ForgeLink link = GitHubRequestLink.parse(urlOf("https://github.com/nbbrd/heylogs/pull/172"));

        assertThat(GitHubMessageFetcher.REQUEST.buildApiUrl(link, urlOf("https://api.github.com")))
                .hasToString("https://api.github.com/repos/nbbrd/heylogs/pulls/172");
    }

    @Test
    void testBuildApiUrlUnsupportedLink() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> GitHubMessageFetcher.ISSUE.buildApiUrl(
                        new UnsupportedForgeLink(), urlOf("https://api.github.com")))
                .withMessageContaining("Unsupported link type");
    }

    private static final class UnsupportedForgeLink implements ForgeLink {

        @Override
        public @NonNull URL getBase() {
            return toURL();
        }

        @Override
        public @NonNull java.net.URL toURL() {
            return urlOf("https://github.com");
        }

        @Override
        public nbbrd.heylogs.spi.ForgeRef toRef(nbbrd.heylogs.spi.ForgeRef baseRef) {
            return null;
        }
    }
}
