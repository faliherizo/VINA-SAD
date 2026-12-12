package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.plateforme.GererLesParametres;
import ca.vinaitsolution.telesoin.application.plateforme.VueChamp;
import ca.vinaitsolution.telesoin.application.signature.FournisseursDeSignatureElectronique;
import ca.vinaitsolution.telesoin.application.signature.VoiesDeSignatureRetenues;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametreNonOfferte;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.VoieDeSignatureNonOfferte;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat de la signature au choix (US-636, ADR-0242), joué sur chaque SGBD avec l'application démarrée, sans VinaSign
 * configuré : la voie se fixe et se relit dans l'historique des paramètres de l'établissement, seules les voies offertes
 * se proposent et se fixent, et une voie en vigueur que la configuration n'offre plus est refusée, sans autre voie.
 */
public interface ContratDeLaSignatureAuChoix extends BaseDuContratJpa {

    String MODULE = "plateforme";
    String SCEAU = "signatureFournisseur";

    GererLesParametres gererLesParametres();

    FournisseursDeSignatureElectronique fournisseursDeSignature();

    VoiesDeSignatureRetenues voiesDeSignature();

    private static ContexteAutorisation administration(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("admin.essai", etablissement, Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
    }

    private VueChamp champ(IdentifiantEtablissement etablissement, String cle) {
        return sous(etablissement, () -> gererLesParametres().lister(administration(etablissement))).stream()
                .filter(module -> module.module().equals(MODULE)).findFirst().orElseThrow().champs().stream()
                .filter(champ -> champ.cle().equals(cle)).findFirst().orElseThrow();
    }

    private String fournisseurDuSceau(IdentifiantEtablissement etablissement) {
        return sous(etablissement, () -> fournisseursDeSignature().pour(etablissement).fournisseur());
    }

    @Test
    @DisplayName("rien de fixé : « plateforme » en vigueur, la configuration scelle en interne; VinaSign non proposé")
    default void rienDeFixe() {
        IdentifiantEtablissement ici = etablissementNeuf();

        assertThat(champ(ici, SCEAU).defaut()).isEqualTo("plateforme");
        assertThat(champ(ici, SCEAU).choix()).containsExactly("plateforme", "interne");
        assertThat(champ(ici, "signatureSurPlaceFournisseur").choix()).doesNotContain("vinasign");
        assertThat(fournisseurDuSceau(ici)).isEqualTo("interne");
    }

    @Test
    @DisplayName("la voie fixée s'inscrit à l'historique et se relit, pour cet établissement seul")
    default void voieFixeeEtRelue() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();

        sous(ici, () -> gererLesParametres().fixer(administration(ici), MODULE, SCEAU, "interne", null));

        assertThat(sous(ici, () -> voiesDeSignature().retenue(ici, UsageDeSignature.SCEAU)))
                .isEqualTo(VoieDeSignature.INTERNE);
        assertThat(sous(ailleurs, () -> voiesDeSignature().retenue(ailleurs, UsageDeSignature.SCEAU)))
                .isEqualTo(VoieDeSignature.SELON_LA_PLATEFORME);
        assertThat(fournisseurDuSceau(ici)).isEqualTo("interne");
    }

    @Test
    @DisplayName("VinaSign non configuré : le fixer est refusé, et rien n'est inscrit")
    default void voieNonOfferteRefusee() {
        IdentifiantEtablissement ici = etablissementNeuf();

        assertThatThrownBy(() -> sous(ici, () -> gererLesParametres().fixer(administration(ici), MODULE, SCEAU,
                "vinasign", null))).isInstanceOf(ValeurDeParametreNonOfferte.class);
        assertThat(jdbcDeLApplication().queryForObject("select count(*) from parametre_etablissement "
                + "where etablissement = ? and module_cle = ?", Integer.class, ici.code(), MODULE)).isZero();
    }

    @Test
    @DisplayName("VinaSign retenu puis retiré de la configuration : le sceau est refusé, jamais fait par l'interne")
    default void voieEnVigueurRetiree() {
        IdentifiantEtablissement ici = etablissementNeuf();
        jdbcDeLApplication().update("insert into parametre_etablissement (etablissement, module_cle, cle, saisie_a, "
                        + "valeur, effectif_du, auteur) values (?, ?, ?, ?, ?, ?, ?)", ici.code(), MODULE, SCEAU,
                Timestamp.from(Instant.parse("2026-01-01T12:00:00Z")), "vinasign", Date.valueOf(LocalDate.of(2026, 1, 1)),
                "admin.essai");

        assertThatThrownBy(() -> fournisseurDuSceau(ici)).isInstanceOf(VoieDeSignatureNonOfferte.class)
                .hasMessageContaining(SCEAU);
    }
}
