package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.consentement.DepotReportsDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.ReportDeConsentement;
import ca.vinaitsolution.telesoin.domain.identite.AvisAuCompte;
import ca.vinaitsolution.telesoin.domain.identite.DepotAvisAuxComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotSuspensionsDeComptes;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.identite.NatureDAvisAuCompte;
import ca.vinaitsolution.telesoin.domain.identite.SuspensionDeCompte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-647 (ADR-0244) — contrat des dépôts du compte de l'usager à la fusion, joué sur chaque SGBD sous le cloisonnement :
 * suspensions, avis aux comptes et reports de consentement s'écrivent, se relisent à l'identique, se remplacent par
 * identifiant, et ne se voient que dans leur établissement.
 */
public interface ContratDesDepotsDuCompteALaFusion extends BaseDuContratJpa {

    Instant LE = Instant.parse("2026-12-12T15:00:00Z");

    DepotSuspensionsDeComptes suspensions();

    DepotAvisAuxComptes avis();

    DepotReportsDeConsentement reports();

    private static ContexteAutorisation systeme(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.647", etablissement, Set.of(), Set.of());
    }

    @Test
    @DisplayName("une suspension s'écrit, se relit par sa cause, se lève par remplacement, et reste à son établissement")
    default void suspensionsParCause() {
        IdentifiantEtablissement etablissement = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        UUID cause = UUID.randomUUID();
        SuspensionDeCompte suspension = new SuspensionDeCompte(UUID.randomUUID(), etablissement, "rita-verse",
                MotifDeSuspension.FUSION_DE_DOSSIERS, cause, LE, Optional.empty());

        sous(etablissement, () -> {
            suspensions().enregistrer(suspension);
            return null;
        });
        assertThat(sous(etablissement, () -> suspensions().parCause(systeme(etablissement), cause)))
                .containsExactly(suspension);
        sous(etablissement, () -> {
            suspensions().enregistrer(suspension.lever(LE.plusSeconds(60)));
            return null;
        });

        assertThat(sous(etablissement, () -> suspensions().parCause(systeme(etablissement), cause)))
                .singleElement().satisfies(levee -> assertThat(levee.leveeLe()).contains(LE.plusSeconds(60)));
        assertThat(sous(ailleurs, () -> suspensions().parCause(systeme(ailleurs), cause))).isEmpty();
    }

    @Test
    @DisplayName("les avis non lus d'un compte, dans l'ordre d'émission; lu, un avis n'y est plus mais reste à sa cause")
    default void avisNonLus() {
        IdentifiantEtablissement etablissement = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        UUID cause = UUID.randomUUID();
        AvisAuCompte second = new AvisAuCompte(UUID.randomUUID(), etablissement, "rita-verse",
                NatureDAvisAuCompte.FUSION_ANNULEE, cause, LE.plusSeconds(10), Optional.empty());
        AvisAuCompte premier = new AvisAuCompte(UUID.randomUUID(), etablissement, "rita-verse",
                NatureDAvisAuCompte.DOSSIER_REGROUPE, cause, LE, Optional.empty());
        AvisAuCompte autreCompte = new AvisAuCompte(UUID.randomUUID(), etablissement, "rita-conserve",
                NatureDAvisAuCompte.AUTRE_COMPTE_SUSPENDU, cause, LE, Optional.empty());
        sous(etablissement, () -> {
            avis().enregistrer(second);
            avis().enregistrer(premier);
            avis().enregistrer(autreCompte);
            return null;
        });

        assertThat(sous(etablissement, () -> avis().nonLusDe(systeme(etablissement), "rita-verse")))
                .containsExactly(premier, second);
        sous(etablissement, () -> {
            avis().enregistrer(premier.lu(LE.plusSeconds(20)));
            return null;
        });
        assertThat(sous(etablissement, () -> avis().nonLusDe(systeme(etablissement), "rita-verse")))
                .containsExactly(second);
        assertThat(sous(etablissement, () -> avis().parIdentifiant(systeme(etablissement), premier.identifiant())))
                .hasValueSatisfying(lu -> assertThat(lu.luLe()).contains(LE.plusSeconds(20)));
        assertThat(sous(etablissement, () -> avis().parCause(systeme(etablissement), cause))).hasSize(3);
        assertThat(sous(ailleurs, () -> avis().parIdentifiant(systeme(ailleurs), premier.identifiant()))).isEmpty();
        assertThat(sous(ailleurs, () -> avis().nonLusDe(systeme(ailleurs), "rita-verse"))).isEmpty();
    }

    @Test
    @DisplayName("un report de consentement s'écrit, se clôt par remplacement, et reste à son établissement")
    default void reportsClos() {
        IdentifiantEtablissement etablissement = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        UUID cause = UUID.randomUUID();
        ReportDeConsentement report = new ReportDeConsentement(UUID.randomUUID(), etablissement, cause,
                new IdentifiantUsager(UUID.randomUUID()), UUID.randomUUID(), Optional.of(UUID.randomUUID()), LE,
                Optional.empty(), Optional.empty());
        ReportDeConsentement sansAccord = new ReportDeConsentement(UUID.randomUUID(), etablissement, cause,
                report.conserve(), UUID.randomUUID(), Optional.empty(), LE.plusSeconds(1), Optional.empty(),
                Optional.empty());
        sous(etablissement, () -> {
            reports().enregistrer(report);
            reports().enregistrer(sansAccord);
            return null;
        });
        assertThat(sous(etablissement, () -> reports().parCause(systeme(etablissement), cause)))
                .containsExactly(report, sansAccord);

        UUID rendu = UUID.randomUUID();
        sous(etablissement, () -> {
            reports().enregistrer(report.clore(LE.plusSeconds(60), Optional.of(rendu)));
            return null;
        });

        assertThat(sous(etablissement, () -> reports().parCause(systeme(etablissement), cause)).getFirst())
                .satisfies(clos -> {
                    assertThat(clos.retabliLe()).contains(LE.plusSeconds(60));
                    assertThat(clos.retabli()).contains(rendu);
                });
        assertThat(sous(ailleurs, () -> reports().parCause(systeme(ailleurs), cause))).isEmpty();
    }
}
