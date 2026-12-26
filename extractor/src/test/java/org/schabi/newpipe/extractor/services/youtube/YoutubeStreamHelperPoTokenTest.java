package org.schabi.newpipe.extractor.services.youtube;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.localization.ContentCountry;
import org.schabi.newpipe.extractor.localization.Localization;
import org.schabi.newpipe.extractor.utils.JsonUtils;

import java.nio.charset.StandardCharsets;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YoutubeStreamHelperPoTokenTest {

    private static final String VIDEO_ID = "test-video-123";
    private static final String CPN = "test-cpn-456";
    private static final String VISITOR_DATA = "test-visitor-data";
    private static final String PLAYER_TOKEN = "test-player-pot";
    private static final String STREAMING_TOKEN = "test-streaming-pot";

    private String originalClientVersion;

    @BeforeEach
    void prepareClientVersion() throws Exception {
        final Field field = YoutubeParsingHelper.class.getDeclaredField("clientVersion");
        field.setAccessible(true);
        originalClientVersion = (String) field.get(null);
        field.set(null, "2.20261225.00.00");
    }

    @AfterEach
    void restoreClientVersion() throws Exception {
        final Field field = YoutubeParsingHelper.class.getDeclaredField("clientVersion");
        field.setAccessible(true);
        field.set(null, originalClientVersion);
    }

    private static final String RESPONSE_BODY =
            "{\"playabilityStatus\":{\"status\":\"OK\"},"
            + "\"videoDetails\":{\"videoId\":\"test-video-123\"},"
            + "\"streamingData\":{\"formats\":[],\"adaptiveFormats\":[]}}";

    private static final class CapturingDownloader extends Downloader {
        private Request capturedRequest;

        @Override
        public Response execute(final Request request) {
            capturedRequest = request;
            return new Response(
                    200,
                    "OK",
                    Map.of("Content-Type", List.of("application/json")),
                    RESPONSE_BODY,
                    request.url()
            );
        }
    }

    @Test
    void sendsWebPlayerRequestWithPoTokenAndVisitorData() throws Exception {
        final CapturingDownloader downloader = new CapturingDownloader();
        NewPipe.init(downloader, Localization.DEFAULT, ContentCountry.DEFAULT);

        final PoTokenResult tokens = new PoTokenResult(
                VISITOR_DATA,
                PLAYER_TOKEN,
                STREAMING_TOKEN
        );

        final var response = YoutubeStreamHelper.getWebStreamingPlayerResponse(
                Localization.DEFAULT,
                ContentCountry.DEFAULT,
                VIDEO_ID,
                CPN,
                tokens
        );

        assertNotNull(response);
        assertNotNull(downloader.capturedRequest);

        final Request request = downloader.capturedRequest;

        assertTrue(request.url().contains("/player?"));

        final String body = new String(
                request.dataToSend(),
                StandardCharsets.UTF_8
        );

        final var json = JsonUtils.toJsonObject(body);

        assertEquals(VIDEO_ID, json.getString("videoId"));
        assertEquals(CPN, json.getString("cpn"));

        assertEquals(
                VISITOR_DATA,
                json.getObject("context")
                        .getObject("client")
                        .getString("visitorData")
        );

        assertEquals(
                PLAYER_TOKEN,
                json.getObject("serviceIntegrityDimensions")
                        .getString("poToken")
        );

        assertTrue(
                !body.contains(STREAMING_TOKEN),
                "O token de streaming deve ser aplicado à URL de mídia, não ao POST do player"
        );
    }
}
