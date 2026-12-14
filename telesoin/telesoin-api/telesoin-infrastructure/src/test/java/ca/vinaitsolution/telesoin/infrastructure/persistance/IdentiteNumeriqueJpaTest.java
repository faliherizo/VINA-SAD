package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.EchelleDeGarantie;
import ca.vinaitsolution.telesoin.domain.identite.FederationCitoyenne;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-649 (ADR-0264) : le mappage des deux tables de l'identité numérique, sans base. Les écritures et les lectures
 * réelles, sur PostgreSQL et SQL Server, sont éprouvées par {@code IdentiteNumeriqueJpaSur*Test}.
 */
@DisplayName("Identité numérique en JPA : mappage et clé (US-649)")
class IdentiteNumeriqueJpaTest {

    private static final IdentifiantEtablissement SQ_CN = IdentifiantEtablissement.capitaleNationale();
    private static final Instant A = Instant.parse("2026-12-14T14:00:00Z");
    private static final String EMETTEUR = "https://id.exemple/realms/citoyen";

    private static FederationCitoyenne federation(List<String> portees, String approbation) {
        return FederationCitoyenne.declarer(new FederationCitoyenne.Declaration(SQ_CN, "Identité numérique (simulée)",
                        URI.create(EMETTEUR), "telesoin", new ReferenceDeSecret("env:OIDC_CITOYEN"), portees, approbation,
                        true),
                new EchelleDeGarantie(List.of("loa1", "loa2", "loa3")), "loa2", "exploitant", A);
    }

    @Test
    @DisplayName("la fédération revient telle qu'écrite; sans portée supplémentaire, la colonne reste NULL (Oracle)")
    void federationSansPortee() {
        FederationCitoyenneJpa ligne = FederationCitoyenneJpa.de(SQ_CN).decrire(federation(List.of(), null));

        assertThat(ligne.getId()).isEqualTo("SQ-CN");
        FederationCitoyenne relue = ligne.versDomaine();
        assertThat(relue.fournisseur().portees()).isEmpty();
        assertThat(relue.fournisseur().secret().valeur()).isEqualTo("env:OIDC_CITOYEN");
        assertThat(relue.echelle().enTexte()).isEqualTo("loa1 loa2 loa3");
        assertThat(relue.garantieMinimale()).isEqualTo("loa2");
        assertThat(relue.active()).isTrue();
        assertThat(relue.fournisseur().modifieePar()).isEqualTo("exploitant");
        assertThat(relue.fournisseur().modifieeA()).isEqualTo(A);
    }

    @Test
    @DisplayName("des portées approuvées reviennent dans l'ordre, séparées puis réunies par une espace")
    void federationAvecPortees() {
        FederationCitoyenne relue = FederationCitoyenneJpa.de(SQ_CN)
                .decrire(federation(List.of("profile", "email"), "DSI-2026-200")).versDomaine();

        assertThat(relue.fournisseur().portees()).containsExactly("profile", "email");
        assertThat(relue.fournisseur().approbationDesAttributs()).isEqualTo("DSI-2026-200");
    }

    @Test
    @DisplayName("la liaison revient telle qu'écrite, et sa clé est l'identité dans son établissement")
    void liaison() {
        LiaisonALIdentiteNumerique liaison = new LiaisonALIdentiteNumerique(SQ_CN,
                new SujetInstitutionnel(EMETTEUR, "sub-rita"), "u7kq-3mpx-9w", A);

        LiaisonALIdentiteNumeriqueJpa ligne = LiaisonALIdentiteNumeriqueJpa.de(liaison);

        assertThat(ligne.versDomaine()).isEqualTo(liaison);
        LiaisonALIdentiteNumeriqueJpa.Cle cle = ligne.getId();
        assertThat(cle).isEqualTo(new LiaisonALIdentiteNumeriqueJpa.Cle("SQ-CN", EMETTEUR, "sub-rita"))
                .hasSameHashCodeAs(new LiaisonALIdentiteNumeriqueJpa.Cle("SQ-CN", EMETTEUR, "sub-rita"))
                .isNotEqualTo(new LiaisonALIdentiteNumeriqueJpa.Cle("SQ-AT", EMETTEUR, "sub-rita"))
                .isNotEqualTo(new LiaisonALIdentiteNumeriqueJpa.Cle("SQ-CN", "https://autre.exemple", "sub-rita"))
                .isNotEqualTo(new LiaisonALIdentiteNumeriqueJpa.Cle("SQ-CN", EMETTEUR, "sub-autre"))
                .isNotEqualTo("SQ-CN|sub-rita");
        assertThat(new LiaisonALIdentiteNumeriqueJpa.Cle()).isEqualTo(new LiaisonALIdentiteNumeriqueJpa.Cle(null, null,
                null));
    }
}
