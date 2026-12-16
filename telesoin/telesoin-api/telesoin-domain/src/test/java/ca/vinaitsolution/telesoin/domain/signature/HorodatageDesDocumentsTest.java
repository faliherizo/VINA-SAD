package ca.vinaitsolution.telesoin.domain.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

@DisplayName("US-653 — horodaté, ou simplement signé : une règle par document (ADR-0273)")
class HorodatageDesDocumentsTest {

    @ParameterizedTest(name = "{0} : {1}")
    @DisplayName("ce que recommande l'analyse, document par document")
    @CsvSource({"VERSION_DE_PLAN,SI_OFFERT", "ADDENDA_DE_NOTE,SI_OFFERT", "MANIFESTE_D_EXPORT,SI_OFFERT",
            "FICHE_DE_FORMULAIRE,NON_REQUIS", "NOTE_D_INTERVENTION,NON_REQUIS", "CONFIRMATION_DE_SERVICE,NON_REQUIS"})
    void recommandation(DocumentAHorodater document, ExigenceDHorodatage recommandee) {
        assertThat(document.recommandee()).isEqualTo(recommandee);
    }

    @ParameterizedTest
    @EnumSource(DocumentAHorodater.class)
    @DisplayName("chaque document se retrouve par son type et par son paramètre")
    void retrouve(DocumentAHorodater document) {
        assertThat(DocumentAHorodater.duType(new TypeDeDocument(document.code()))).isEqualTo(document);
        assertThat(DocumentAHorodater.duParametre(document.parametre())).contains(document);
    }

    @Test
    @DisplayName("un type sans règle est un oubli de conception; un autre paramètre n'en règle aucun")
    void inconnus() {
        assertThatThrownBy(() -> DocumentAHorodater.duType(new TypeDeDocument("recette")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("« recette »");
        assertThat(DocumentAHorodater.duParametre("signatureFournisseur")).isEmpty();
    }

    @Test
    @DisplayName("trois exigences : signature seule, horodaté si offert, obligatoire")
    void exigences() {
        assertThat(ExigenceDHorodatage.codes()).containsExactly("non-requis", "si-offert", "requis");
        assertThat(ExigenceDHorodatage.de("requis")).isEqualTo(ExigenceDHorodatage.REQUIS);
        assertThat(ExigenceDHorodatage.NON_REQUIS.estRecherche()).isFalse();
        assertThat(ExigenceDHorodatage.SI_OFFERT.estRecherche()).isTrue();
        assertThat(ExigenceDHorodatage.SI_OFFERT.estObligatoire()).isFalse();
        assertThat(ExigenceDHorodatage.REQUIS.estRecherche()).isTrue();
        assertThat(ExigenceDHorodatage.REQUIS.estObligatoire()).isTrue();
        assertThatThrownBy(() -> ExigenceDHorodatage.de("parfois")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("« parfois »");
    }

    @Test
    @DisplayName("le refus nomme le paramètre à corriger")
    void refus() {
        assertThat(new HorodatageNonOffert(DocumentAHorodater.ADDENDA_DE_NOTE))
                .hasMessageContaining("« horodatageAddendaDeNote »").hasMessageContaining("rien n'est signé");
    }

    @Test
    @DisplayName("l'offre dit si un fournisseur tiers est configuré pour un usage")
    void tiers() {
        OffreDesVoiesDeSignature offre = OffreDesVoiesDeSignature.de(Map.of(UsageDeSignature.SCEAU, Set.of("vinasign")));
        assertThat(offre.aUnTiers(UsageDeSignature.SCEAU)).isTrue();
        assertThat(offre.aUnTiers(UsageDeSignature.SUR_PLACE)).isFalse();
    }
}
