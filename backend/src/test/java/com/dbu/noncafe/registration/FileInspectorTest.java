package com.dbu.noncafe.registration;

import static org.junit.jupiter.api.Assertions.*;

import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.support.TestProps;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class FileInspectorTest {
    private final FileInspector inspector = new FileInspector(TestProps.props());

    private static byte[] pdf(String body) {
        return ("%PDF-1.4\n" + body + "\n%%EOF").getBytes(StandardCharsets.ISO_8859_1);
    }

    private static byte[] image(String format) throws Exception {
        BufferedImage img = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    private void assertRejected(MockMultipartFile f) {
        ApiException ex = assertThrows(ApiException.class, () -> inspector.inspectAll(List.of(f)));
        assertEquals(ErrorCode.FILE_REJECTED, ex.getCode());
    }

    @Test
    void acceptsRealPdfJpegAndPng() throws Exception {
        assertEquals(FileInspector.Type.PDF, inspector.inspect(new MockMultipartFile("documents", "a.pdf", "application/pdf", pdf("1 0 obj <<>> endobj"))).type());
        assertEquals(FileInspector.Type.JPEG, inspector.inspect(new MockMultipartFile("documents", "a.jpg", "image/jpeg", image("jpg"))).type());
        assertEquals(FileInspector.Type.PNG, inspector.inspect(new MockMultipartFile("documents", "a.png", "image/png", image("png"))).type());
    }

    @Test
    void rejectsAnExecutableRenamedToPdf() {
        assertRejected(new MockMultipartFile("documents", "invoice.pdf", "application/pdf", "MZ\u0090\u0000 not a pdf".getBytes(StandardCharsets.ISO_8859_1)));
    }

    @Test
    void rejectsWhenDeclaredTypeDoesNotMatchContent() throws Exception {
        assertRejected(new MockMultipartFile("documents", "a.png", "image/png", pdf("x")));
    }

    @Test
    void rejectsPdfWithJavaScript() {
        assertRejected(new MockMultipartFile("documents", "a.pdf", "application/pdf", pdf("<< /JS (app.alert(1)) /S /JavaScript >>")));
    }

    @Test
    void rejectsTruncatedPdfEmptyAndOversizeFiles() {
        assertRejected(new MockMultipartFile("documents", "a.pdf", "application/pdf", "%PDF-1.4 no end marker".getBytes(StandardCharsets.ISO_8859_1)));
        assertThrows(ApiException.class, () -> inspector.inspectAll(List.of(new MockMultipartFile("documents", "e.pdf", "application/pdf", new byte[0]))));
        byte[] big = new byte[5_242_881];
        System.arraycopy("%PDF-".getBytes(StandardCharsets.ISO_8859_1), 0, big, 0, 5);
        assertRejected(new MockMultipartFile("documents", "big.pdf", "application/pdf", big));
    }

    @Test
    void enforcesFileCountAndAtLeastOne() throws Exception {
        MockMultipartFile ok = new MockMultipartFile("documents", "a.pdf", "application/pdf", pdf("x"));
        assertThrows(ApiException.class, () -> inspector.inspectAll(List.of()));
        assertThrows(ApiException.class, () -> inspector.inspectAll(List.of(ok, ok, ok, ok))); // max 3
        assertEquals(3, inspector.inspectAll(List.of(ok, ok, ok)).size());
    }

    @Test
    void displayNameIsSanitisedAndNeverAPath() {
        assertEquals("evil.pdf", FileInspector.displayName("../../etc/evil.pdf", FileInspector.Type.PDF));
        assertEquals("a_b_.pdf", FileInspector.displayName("a<b>.pdf", FileInspector.Type.PDF));
        assertEquals("document.pdf", FileInspector.displayName("", FileInspector.Type.PDF));
    }
}
