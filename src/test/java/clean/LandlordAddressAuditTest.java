package clean;

import clean.LandlordAddressAudit.Check;
import models.Apartment;
import models.FeatureType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LandlordAddressAuditTest {

    private static final LandlordAddressAudit EMPTY = new LandlordAddressAudit(Map.of(), Map.of());

    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("608 Rentals", "608 Properties"),
            Map.entry("608 Rental Properties", "608 Properties"),
            Map.entry("608 Rental Properteis", "608 Properties"),
            Map.entry("EKIM-PT", "EKIM Properties"),
            Map.entry("EKIM Properties", "EKIM Properties"),
            Map.entry("Dillaber Properties", "Dillaber Properties"),
            Map.entry("Dillabar Properties", "Dillaber Properties"),
            Map.entry("Coleman Properties", "Coleman Properties"),
            Map.entry("Colemen Properties", "Coleman Properties"),
            Map.entry("Benson Properties", "Benson Properties"),
            Map.entry("Benson Management", "Benson Properties"),
            Map.entry("Munson Realty", "Munson Realty"),
            Map.entry("Common Ground Property", "Munson Realty"),
            Map.entry("Three Sixty Real Estate", "Three Sixty"),
            Map.entry("Three Sixty", "Three Sixty"));

    private static final Map<String, String> BUILDINGS = Map.of(
            "Lancer Village", "Wise Properties",
            "Off-Campus La Crosse", "Hilton Properties",
            "Canterbury", "*");

    private final LandlordAddressAudit audit = new LandlordAddressAudit(ALIASES, BUILDINGS);

    @Test
    void title_landlord_is_text_before_first_separator() {
        assertEquals("Off-Campus La Crosse",
                LandlordAddressAudit.titleLandlord("Off-Campus La Crosse – 5br/1ba – 312 9th St N"));
        assertEquals("Off-Campus La Crosse",
                LandlordAddressAudit.titleLandlord("Off-Campus La Crosse - 5br/1ba - 312 9th St N"));
    }

    @Test
    void title_landlord_is_missing_when_title_starts_with_bed_bath_or_number() {
        assertNull(LandlordAddressAudit.titleLandlord("5br/1ba – 312 9th St N"));
        assertNull(LandlordAddressAudit.titleLandlord("1ba Studio – 312 9th St N"));
        assertNull(LandlordAddressAudit.titleLandlord(null));
    }

    @Test
    void landlord_name_starting_with_a_number_is_not_mistaken_for_address() {
        String title = "608 Rentals – 2br/1ba – 1324 Vine St";
        assertEquals("608 Rentals", LandlordAddressAudit.titleLandlord(title));
        assertEquals("1324 Vine St", LandlordAddressAudit.titleAddress(title));
    }

    @Test
    void title_address_is_first_segment_starting_with_house_number() {
        assertEquals("709 12th St S",
                LandlordAddressAudit.titleAddress("Lancer Village – 2br/1.5ba – 709 12th St S- Inquire Pets"));
        assertEquals("312 9th St N",
                LandlordAddressAudit.titleAddress("Off-Campus La Crosse – 5br/1ba – 312 9th St N – Available 6/1/2028"));
        assertNull(LandlordAddressAudit.titleAddress("Wise – 1ba Studio – Available Now"));
    }

    @Test
    void landlord_agrees_ignoring_case_punctuation_and_company_suffix() {
        assertEquals(Check.AGREE, EMPTY.compareLandlord(
                "Off-Campus La Crosse", "Off-Campus La Crosse, LLC"));
        assertEquals(Check.AGREE, EMPTY.compareLandlord("Wise Properties", "Wise"));
        assertEquals(Check.AGREE, EMPTY.compareLandlord("G&N Properties", "g&n properties"));
    }

    @Test
    void landlord_conflicts_when_names_differ() {
        assertEquals(Check.CONFLICT, EMPTY.compareLandlord("Miller Properties", "Wise Properties"));
    }

    @Test
    void landlord_missing_categories() {
        assertEquals(Check.TITLE_MISSING, EMPTY.compareLandlord(null, "Wise Properties"));
        assertEquals(Check.FIELD_MISSING, EMPTY.compareLandlord("Wise Properties", ""));
        assertEquals(Check.FIELD_MISSING, EMPTY.compareLandlord("Wise Properties", null));
    }

    @Test
    void spelling_variants_agree_through_the_alias_map() {
        assertEquals(Check.AGREE, audit.compareLandlord("608 Rentals", "608 Rental Properteis"));
        assertEquals(Check.AGREE, audit.compareLandlord("EKIM-PT", "EKIM Properties"));
        assertEquals(Check.AGREE, audit.compareLandlord("Dillaber Properties", "Dillabar Properties"));
        assertEquals(Check.AGREE, audit.compareLandlord("Coleman Properties", "Colemen Properties"));
        assertEquals(Check.AGREE, audit.compareLandlord("Benson Properties", "Benson Management"));
        assertEquals(Check.AGREE, audit.compareLandlord("Munson Realty", "Common Ground Property"));
        assertEquals(Check.AGREE, audit.compareLandlord("Three Sixty-Aguilera", "Three Sixty Real Estate"));
    }

    @Test
    void building_name_versus_matching_manager_is_building_vs_manager() {
        assertEquals(Check.BUILDING_VS_MANAGER, audit.compareLandlord("Lancer Village", "Wise Properties"));
        assertEquals(Check.BUILDING_VS_MANAGER, audit.compareLandlord("Off-Campus La Crosse", "Hilton Properties"));
    }

    @Test
    void building_name_versus_unrelated_manager_is_still_conflict() {
        assertEquals(Check.CONFLICT, audit.compareLandlord("Lancer Village", "Miller Properties"));
    }

    @Test
    void wildcard_manager_matches_any_field() {
        assertEquals(Check.BUILDING_VS_MANAGER, audit.compareLandlord("Canterbury", "Three Sixty Real Estate"));
        assertEquals(Check.BUILDING_VS_MANAGER, audit.compareLandlord("Canterbury", "Someone Else"));
    }

    @Test
    void alias_collision_with_different_canonicals_is_rejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new LandlordAddressAudit(
                        Map.of("Wise LLC", "Wise Properties", "Wise Inc", "Miller Properties"),
                        Map.of()));
        assertTrue(e.getMessage().contains("collision"), e.getMessage());
    }

    @Test
    void address_agrees_with_breadcrumb_city_and_street_abbreviations() {
        assertEquals(Check.AGREE, LandlordAddressAudit.compareAddress("312 9th St N", "312 9th St N La Crosse WI"));
        assertEquals(Check.AGREE, LandlordAddressAudit.compareAddress("100 North Ave", "100 N Ave La Crosse WI"));
        assertEquals(Check.AGREE, LandlordAddressAudit.compareAddress("624 8th St S 8th St S", "624 8th St S La Crosse WI"));
    }

    @Test
    void address_minor_difference_for_ordinal_typo_and_unit_words() {
        assertEquals(Check.MINOR_DIFFERENCE,
                LandlordAddressAudit.compareAddress("330 21th St N", "330 21st St N La Crosse WI"));
        assertEquals(Check.MINOR_DIFFERENCE,
                LandlordAddressAudit.compareAddress("624 8th St S 8th St S", "624 8th St S Up La Crosse WI"));
        // One side is already a word-run of the other, so the strict pass agrees.
        // Unit words only become MINOR_DIFFERENCE when they break that overlap, as in the 542 case above.
        assertEquals(Check.AGREE,
                LandlordAddressAudit.compareAddress("312 9th St N", "312 9th St N Apt 2 La Crosse WI"));
    }

    @Test
    void address_conflicts_on_different_house_number_or_street() {
        assertEquals(Check.CONFLICT, LandlordAddressAudit.compareAddress("1 Main St", "11 Main St La Crosse WI"));
        assertEquals(Check.CONFLICT, LandlordAddressAudit.compareAddress("312 9th St N", "418 9th St N La Crosse WI"));
        assertEquals(Check.CONFLICT, LandlordAddressAudit.compareAddress("312 9th St N", "312 Cass St La Crosse WI"));
    }

    @Test
    void address_missing_categories() {
        assertEquals(Check.TITLE_MISSING, LandlordAddressAudit.compareAddress(null, "312 9th St N La Crosse WI"));
        assertEquals(Check.FIELD_MISSING, LandlordAddressAudit.compareAddress("312 9th St N", ""));
    }

    @Test
    void check_reads_title_landlord_field_and_breadcrumb_from_listing() {
        Apartment apt = new Apartment("424", "https://example.com/424");
        apt.setRawTitle("Off-Campus La Crosse – 5br/1ba – 312 9th St N – Available 6/1/2028 | All Rental Listings");
        apt.setFeature(FeatureType.LANDLORD, "Off-Campus La Crosse, LLC");
        apt.setAddress("312 9th St N La Crosse WI");

        LandlordAddressAudit.Result result = EMPTY.check(apt);

        assertEquals("Off-Campus La Crosse", result.titleLandlord());
        assertEquals(Check.AGREE, result.landlord());
        assertEquals("312 9th St N", result.titleAddress());
        assertEquals(Check.AGREE, result.address());
    }

    @Test
    void loadDefault_reads_data_files() throws Exception {
        LandlordAddressAudit loaded = LandlordAddressAudit.loadDefault();
        assertTrue(loaded.aliasCount() > 0);
        assertTrue(loaded.buildingCount() > 0);
        assertEquals(Check.AGREE, loaded.compareLandlord("608 Rentals", "608 Rental Properteis"));
        assertEquals(Check.BUILDING_VS_MANAGER, loaded.compareLandlord("Lancer Village", "Wise Properties"));
        assertEquals(Check.BUILDING_VS_MANAGER, loaded.compareLandlord("Off-Campus La Crosse", "Hilton Properties"));
    }
}
