/**
 * Read-only comparison of the landlord and street address on each listing page:
 * the title against the site's Landlord field and the breadcrumb address.
 * Used to flag listings for review; it never modifies listings.
 *
 * @author Andrew Peirce
 */
package clean;

import models.Apartment;
import models.FeatureType;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class LandlordAddressAudit {

    public enum Check {
        AGREE, MINOR_DIFFERENCE, BUILDING_VS_MANAGER, CONFLICT, TITLE_MISSING, FIELD_MISSING
    }

    /**
     * @param titleLandlord  landlord text from the title, or null
     * @param fieldLandlord  the site's Landlord field, or null
     * @param landlord       comparison result for the landlord
     * @param titleAddress   street address segment from the title, or null
     * @param fieldAddress   breadcrumb address, or null
     * @param address        comparison result for the address
     */
    public record Result(
            String titleLandlord,
            String fieldLandlord,
            Check landlord,
            String titleAddress,
            String fieldAddress,
            Check address) {
    }

    public static final Path BUILDINGS_FILE = Path.of("data", "landlord_buildings.csv");

    /** Title segments are separated by an en dash, or a hyphen with spaces around it. */
    private static final Pattern LANDLORD_SEPARATOR = Pattern.compile("\\s*–\\s*|\\s+-\\s+");

    /** Address segments may also be separated by a hyphen with no spaces, as in "709 12th St S- Inquire". */
    private static final Pattern ADDRESS_SEPARATOR = Pattern.compile("\\s*[–-]\\s*");

    /** A street address starts with a house number followed by a word that is not a bed/bath token. */
    private static final Pattern STREET_START = Pattern.compile(
            "^\\d+\\s+(?!(?:bedrooms?|beds?|br|bd|b|bathrooms?|baths?|ba|studio|efficiency)\\b)\\S.*$",
            Pattern.CASE_INSENSITIVE);

    /** A segment is a street only if it also ends with a street-type word; this keeps "608 Rentals" out. */
    private static final Set<String> STREET_SUFFIXES = Set.of(
            "st", "street", "ave", "avenue", "dr", "drive", "blvd", "boulevard", "rd", "road",
            "ct", "court", "pl", "place", "ln", "lane", "way", "ter", "terrace", "cir", "circle",
            "pkwy", "hwy");

    private static final Map<String, String> STREET_WORDS = Map.ofEntries(
            Map.entry("north", "n"), Map.entry("south", "s"),
            Map.entry("east", "e"), Map.entry("west", "w"),
            Map.entry("street", "st"), Map.entry("avenue", "ave"),
            Map.entry("road", "rd"), Map.entry("drive", "dr"),
            Map.entry("boulevard", "blvd"), Map.entry("place", "pl"),
            Map.entry("court", "ct"), Map.entry("lane", "ln"),
            Map.entry("terrace", "ter"), Map.entry("circle", "cir"));

    private static final Set<String> COMPANY_WORDS =
            Set.of("llc", "inc", "ltd", "co", "corp", "company", "the");

    /** City and state text that a breadcrumb address may carry after the street. */
    private static final Pattern CITY_SUFFIX = Pattern.compile(
            "\\s+(la crosse|onalaska|holmen|west salem|la crescent|bangor|sparta|westby|coon valley)$");

    private static final Pattern ORDINAL_SUFFIX = Pattern.compile("^(\\d+)(st|nd|rd|th)$");

    private static final Pattern TRAILING_UNIT_WORD = Pattern.compile(
            "\\s+(up|upper|upstairs|down|dwn|lower|downstairs)$");

    private static final Pattern TRAILING_UNIT_NUMBER = Pattern.compile(
            "\\s+(apt|unit|ste|suite)\\s+[a-z0-9]+$");

    private static final String ANY_MANAGER = "*";

    /** normalized alias -> normalized canonical landlord name */
    private final Map<String, String> aliasIndex;
    /** normalized building name -> normalized manager, or {@code *} */
    private final Map<String, String> buildingIndex;

    public LandlordAddressAudit(Map<String, String> landlordAliases, Map<String, String> buildings) {
        this.aliasIndex = buildAliasIndex(landlordAliases);
        this.buildingIndex = buildBuildingIndex(buildings);
    }

    /**
     * Loads {@code data/landlord_aliases.csv} and {@code data/landlord_buildings.csv}.
     *
     * @throws IOException if either file is missing or unreadable
     */
    public static LandlordAddressAudit loadDefault() throws IOException {
        return new LandlordAddressAudit(
                KeyValueCsv.load(DataCleaner.LANDLORD_FILE, "alias", "canonical"),
                KeyValueCsv.load(BUILDINGS_FILE, "building", "manager"));
    }

    public int aliasCount() {
        return aliasIndex.size();
    }

    public int buildingCount() {
        return buildingIndex.size();
    }

    public Result check(Apartment apt) {
        String titleText = BedBathParser.stripSiteSuffix(apt.getRawTitle());
        String titleLandlord = titleLandlord(titleText);
        String fieldLandlord = apt.getFeature(FeatureType.LANDLORD);
        String titleAddress = titleAddress(titleText);
        String fieldAddress = apt.getAddress();
        return new Result(
                titleLandlord,
                fieldLandlord,
                compareLandlord(titleLandlord, fieldLandlord),
                titleAddress,
                fieldAddress,
                compareAddress(titleAddress, fieldAddress));
    }

    /**
     * @return the text before the first separator, or null if it looks like a bed/bath or address segment
     */
    static String titleLandlord(String titleText) {
        if (titleText == null || titleText.isBlank()) {
            return null;
        }
        String first = LANDLORD_SEPARATOR.split(titleText.strip(), 2)[0].strip();
        if (first.isEmpty() || looksLikeStreet(first)) {
            return null;
        }
        BedBathParser.Counts counts = BedBathParser.parseTitle(first);
        if (counts.baths() != null) {
            return null;
        }
        if (counts.beds() != null && Character.isDigit(first.charAt(0))) {
            return null;
        }
        return first;
    }

    /**
     * @return the first title segment that looks like a street address, or null
     */
    static String titleAddress(String titleText) {
        if (titleText == null || titleText.isBlank()) {
            return null;
        }
        for (String segment : ADDRESS_SEPARATOR.split(titleText.strip())) {
            String trimmed = segment.strip();
            if (looksLikeStreet(trimmed)) {
                return trimmed;
            }
        }
        return null;
    }

    private static boolean looksLikeStreet(String segment) {
        if (!STREET_START.matcher(segment).matches()) {
            return false;
        }
        for (String token : segment.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").strip().split(" ")) {
            if (STREET_SUFFIXES.contains(token)) {
                return true;
            }
        }
        return false;
    }

    Check compareLandlord(String titleLandlord, String fieldLandlord) {
        String title = normalizeLandlord(titleLandlord);
        if (title.isEmpty()) {
            return Check.TITLE_MISSING;
        }
        String field = normalizeLandlord(fieldLandlord);
        if (field.isEmpty()) {
            return Check.FIELD_MISSING;
        }

        String t = aliasIndex.getOrDefault(title, title);
        String f = aliasIndex.getOrDefault(field, field);
        if (containsWords(t, f) || containsWords(f, t)) {
            return Check.AGREE;
        }

        String manager = buildingIndex.get(title);
        if (manager != null && (ANY_MANAGER.equals(manager)
                || containsWords(f, manager)
                || containsWords(manager, f))) {
            return Check.BUILDING_VS_MANAGER;
        }
        return Check.CONFLICT;
    }

    static Check compareAddress(String titleAddress, String fieldAddress) {
        String title = normalizeAddress(titleAddress);
        if (title.isEmpty()) {
            return Check.TITLE_MISSING;
        }
        String field = normalizeAddress(stripCityState(fieldAddress));
        if (field.isEmpty()) {
            return Check.FIELD_MISSING;
        }
        if (sameNumberAndOverlap(title, field)) {
            return Check.AGREE;
        }
        if (sameNumberAndOverlap(loosen(title), loosen(field))) {
            return Check.MINOR_DIFFERENCE;
        }
        return Check.CONFLICT;
    }

    static String normalizeLandlord(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (String token : text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").strip().split(" ")) {
            if (!token.isEmpty() && !COMPANY_WORDS.contains(token)) {
                out.append(token).append(' ');
            }
        }
        return out.toString().strip();
    }

    static String normalizeAddress(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (String token : text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").strip().split(" ")) {
            out.append(STREET_WORDS.getOrDefault(token, token)).append(' ');
        }
        return out.toString().strip();
    }

    private static String stripCityState(String address) {
        if (address == null) {
            return null;
        }
        String text = address.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").strip();
        text = text.replaceAll("\\s+wi$", "");
        text = CITY_SUFFIX.matcher(text).replaceAll("");
        return text;
    }

    /**
     * Ordinal suffixes dropped and trailing unit words removed, so "21th" matches "21st"
     * and "624 8th St S Up" matches "624 8th St S".
     */
    private static String loosen(String normalized) {
        StringBuilder out = new StringBuilder();
        for (String token : normalized.split(" ")) {
            var ordinal = ORDINAL_SUFFIX.matcher(token);
            out.append(ordinal.matches() ? ordinal.group(1) : token).append(' ');
        }
        String text = out.toString().strip();
        text = TRAILING_UNIT_WORD.matcher(text).replaceAll("");
        text = TRAILING_UNIT_NUMBER.matcher(text).replaceAll("");
        return text.strip();
    }

    private static boolean sameNumberAndOverlap(String left, String right) {
        if (left.isEmpty() || right.isEmpty()) {
            return false;
        }
        boolean sameNumber = left.split(" ")[0].equals(right.split(" ")[0]);
        boolean overlaps = containsWords(left, right) || containsWords(right, left);
        return sameNumber && overlaps;
    }

    /**
     * True when the shorter word sequence appears as a whole-word run inside the longer one.
     */
    private static boolean containsWords(String longer, String shorter) {
        return (" " + longer + " ").contains(" " + shorter + " ");
    }

    private static Map<String, String> buildAliasIndex(Map<String, String> aliases) {
        Map<String, String> index = new HashMap<>();
        if (aliases == null) {
            return index;
        }
        for (Map.Entry<String, String> entry : aliases.entrySet()) {
            String key = normalizeLandlord(entry.getKey());
            String canonical = normalizeLandlord(entry.getValue());
            if (key.isEmpty() || canonical.isEmpty()) {
                continue;
            }
            String existing = index.get(key);
            if (existing != null && !existing.equals(canonical)) {
                throw new IllegalArgumentException(
                        "Landlord alias collision: '" + entry.getKey() + "' maps to both '"
                                + existing + "' and '" + canonical + "'");
            }
            index.put(key, canonical);
        }
        return index;
    }

    private static Map<String, String> buildBuildingIndex(Map<String, String> buildings) {
        Map<String, String> index = new HashMap<>();
        if (buildings == null) {
            return index;
        }
        for (Map.Entry<String, String> entry : buildings.entrySet()) {
            String key = normalizeLandlord(entry.getKey());
            if (key.isEmpty()) {
                continue;
            }
            String manager = entry.getValue();
            index.put(key, ANY_MANAGER.equals(manager) ? ANY_MANAGER : normalizeLandlord(manager));
        }
        return index;
    }
}
