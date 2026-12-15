package nbbrd.heylogs;

import static nbbrd.heylogs.spi.URLExtractor.urlOf;

import com.vladsch.flexmark.ast.Heading;
import com.vladsch.flexmark.ast.Link;
import com.vladsch.flexmark.ast.LinkRef;
import com.vladsch.flexmark.ast.Text;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.misc.CharPredicate;
import com.vladsch.flexmark.util.sequence.BasedSequence;
import java.net.URL;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Iterator;
import java.util.regex.Pattern;
import lombok.NonNull;
import nbbrd.design.RepresentableAs;
import nbbrd.design.StaticFactoryMethod;
import nbbrd.design.VisibleForTesting;
import org.jspecify.annotations.Nullable;

@lombok.Value(staticConstructor = "of")
@RepresentableAs(Heading.class)
public class Version implements Section {

    @VisibleForTesting
    static final char HYPHEN = '-';

    @VisibleForTesting
    static final char EN_DASH = '–';

    @VisibleForTesting
    static final char EM_DASH = '—';

    private static final int HEADING_LEVEL = 2;

    private static final String UNRELEASED_KEYWORD = "unreleased";

    private static final char UNRELEASED_SEPARATOR = HYPHEN;

    private static final LocalDate UNRELEASED_DATE = LocalDate.MAX;

    // The unicode en dash ("–") and em dash ("—") are also accepted as separators
    private static final CharPredicate VALID_SEPARATOR = CharPredicate.anyOf(HYPHEN, EN_DASH, EM_DASH);

    private static final String YANKED_KEYWORD = "YANKED";

    private static final Pattern DATE_REF = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

    @lombok.NonNull String ref;

    @Nullable URL link;

    char separator;

    @lombok.NonNull LocalDate date;

    boolean yanked;

    public boolean isUnreleased() {
        return UNRELEASED_KEYWORD.equalsIgnoreCase(ref);
    }

    public boolean isReleased() {
        return !isUnreleased();
    }

    @Override
    public String toString() {
        return "Version(ref=" + ref + ", separator=" + Util.toUnicode(separator) + ", date=" + date + ", yanked="
                + yanked + ")";
    }

    @Override
    public @NonNull Heading toHeading() {
        Heading result = new Heading();
        result.setOpeningMarker(BasedSequence.repeatOf("#", HEADING_LEVEL));
        result.setLevel(HEADING_LEVEL);

        LinkRef firstPart = new LinkRef();
        firstPart.setReferenceOpeningMarker(BasedSequence.of("["));
        firstPart.setReferenceClosingMarker(BasedSequence.of("]"));
        firstPart.setReference(BasedSequence.of(ref));
        result.appendChild(firstPart);

        if (!isUnreleased()) {
            Text secondPart = new Text();
            String dateText = " " + separator + " " + date;
            if (yanked) {
                dateText += " ";
            }
            secondPart.setChars(BasedSequence.of(dateText));
            result.appendChild(secondPart);

            if (yanked) {
                LinkRef yankedPart = new LinkRef();
                yankedPart.setReferenceOpeningMarker(BasedSequence.of("["));
                yankedPart.setReferenceClosingMarker(BasedSequence.of("]"));
                yankedPart.setReference(BasedSequence.of(YANKED_KEYWORD));
                result.appendChild(yankedPart);
            }
        }

        return result;
    }

    @StaticFactoryMethod
    public static @NonNull Version parse(@NonNull Heading heading) throws IllegalArgumentException {
        if (!isVersionLevel(heading)) {
            throw new IllegalArgumentException("Invalid heading level");
        }

        Iterator<Node> parts = heading.getChildIterator();

        if (!parts.hasNext()) {
            throw new IllegalArgumentException("Missing ref part");
        }
        Node firstPart = parts.next();

        String ref;
        URL link;
        if (firstPart instanceof LinkRef) {
            ref = ((LinkRef) firstPart).getReference().toString();
            link = null;
        } else if (firstPart instanceof Link) {
            ref = ((Link) firstPart).getText().toString();
            link = urlOf(((Link) firstPart).getUrl());
        } else {
            throw new IllegalArgumentException("Missing ref link");
        }

        if (ref.equalsIgnoreCase(UNRELEASED_KEYWORD)) {
            if (parts.hasNext()) {
                throw new IllegalArgumentException(
                        "Unexpected additional part: '" + parts.next().getChars() + "'");
            }

            return new Version(ref, link, UNRELEASED_SEPARATOR, UNRELEASED_DATE, false);
        }

        if (!parts.hasNext()) {
            if (DATE_REF.matcher(ref).matches()) {
                try {
                    return new Version(ref, link, HYPHEN, LocalDate.parse(ref), false);
                } catch (DateTimeParseException ex) {
                    throw new IllegalArgumentException("Invalid date format");
                }
            }
            throw new IllegalArgumentException("Missing date part");
        }
        Node secondPart = parts.next();

        char separator = parseSeparator(secondPart);
        LocalDate date = parseDate(secondPart);

        boolean yanked = false;
        if (parts.hasNext()) {
            Node thirdPart = parts.next();
            if (thirdPart instanceof LinkRef
                    && YANKED_KEYWORD.equals(
                            ((LinkRef) thirdPart).getReference().toString())) {
                yanked = true;
            } else {
                throw new IllegalArgumentException("Unexpected additional part: '" + thirdPart.getChars() + "'");
            }
        }

        if (parts.hasNext()) {
            throw new IllegalArgumentException(
                    "Unexpected additional part: '" + parts.next().getChars() + "'");
        }

        return new Version(ref, link, separator, date, yanked);
    }

    private static char parseSeparator(Node secondPart) throws IllegalArgumentException {
        BasedSequence text = secondPart.getChars().trimStart();

        if (!text.startsWith(VALID_SEPARATOR)) {
            throw new IllegalArgumentException("Missing date prefix");
        }

        return text.charAt(0);
    }

    private static LocalDate parseDate(Node secondPart) throws IllegalArgumentException {
        BasedSequence date = secondPart.getChars();

        BasedSequence x = date.safeSubSequence(3).trim();

        try {
            return LocalDate.parse(x);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid date format");
        }
    }

    public static boolean isVersionLevel(Heading heading) {
        return heading.getLevel() == HEADING_LEVEL;
    }

    public static @NonNull LocalDate parseLocalDate(@Nullable String text) throws DateTimeParseException {
        return text == null || text.isEmpty() ? LocalDate.now(ZoneId.systemDefault()) : LocalDate.parse(text);
    }
}
