package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.usager.SuivisDesFiches;
import ca.vinaitsolution.telesoin.domain.identite.DepotSuspensionsDeComptes;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.identite.SuspensionDeCompte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.SuiviDeLaFiche;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-645 (ADR-0244) — contrat des lectures du cycle de vie du compte de l'usager, joué sur chaque SGBD sous le
 * cloisonnement : les suspensions en vigueur d'un compte (motifs de fin du suivi et de décès admis par la base) et le
 * suivi d'une fiche — épisode ouvert, sinon la clôture du dernier.
 */
public interface ContratDuCycleDeVieDuCompte extends BaseDuContratJpa {

    Instant LE = Instant.parse("2026-12-12T15:00:00Z");

    DepotSuspensionsDeComptes suspensions();

    SuivisDesFiches suivis();

    private static ContexteAutorisation systeme(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.645", etablissement, Set.of(), Set.of());
    }

    private static LocalDateTime enBase(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private SuspensionDeCompte suspendre(IdentifiantEtablissement ici, String compte, MotifDeSuspension motif,
                                         Instant le) {
        SuspensionDeCompte suspension = new SuspensionDeCompte(UUID.randomUUID(), ici, compte, motif,
                UUID.randomUUID(), le, Optional.empty());
        sous(ici, () -> {
            suspensions().enregistrer(suspension);
            return null;
        });
        return suspension;
    }

    private IdentifiantUsager usager(IdentifiantEtablissement ici) {
        UUID usager = UUID.randomUUID();
        jdbcDeLApplication().update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, "
                        + "source, creee_a, creee_par) values (?, ?, ?, ?, ?, ?, 'SAISIE_MANUELLE', ?, 'essai.645')",
                dialecte().versBase(usager), ici.code(), "TR" + usager.toString().substring(0, 8).toUpperCase(),
                "Tremblay", "Rita", LocalDate.of(1948, 5, 31), enBase(LE));
        return new IdentifiantUsager(usager);
    }

    private UUID episode(IdentifiantEtablissement ici, IdentifiantUsager usager, String etat, Instant clotureA) {
        UUID episode = UUID.randomUUID();
        jdbcDeLApplication().update("insert into episode_suivi (id, usager_id, etablissement, etat, active_a, "
                        + "cloture_a) values (?, ?, ?, ?, ?, ?)", dialecte().versBase(episode),
                dialecte().versBase(usager.valeur()), ici.code(), etat, enBase(LE.minusSeconds(86_400L * 90)),
                clotureA == null ? null : enBase(clotureA));
        return episode;
    }

    @Test
    @DisplayName("les suspensions en vigueur d'un compte, la plus récente d'abord; levée ou d'ailleurs, absente")
    default void suspensionsEnVigueur() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        SuspensionDeCompte finDuSuivi = suspendre(ici, "rita-645", MotifDeSuspension.FIN_DU_SUIVI, LE);
        SuspensionDeCompte deces = suspendre(ici, "rita-645", MotifDeSuspension.DECES, LE.plusSeconds(60));
        SuspensionDeCompte levee = suspendre(ici, "rita-645", MotifDeSuspension.FUSION_DE_DOSSIERS, LE.plusSeconds(1));
        sous(ici, () -> {
            suspensions().enregistrer(levee.lever(LE.plusSeconds(2)));
            return null;
        });
        suspendre(ici, "autre-645", MotifDeSuspension.DECES, LE);
        suspendre(ailleurs, "rita-645", MotifDeSuspension.DECES, LE);

        assertThat(sous(ici, () -> suspensions().enVigueurDuCompte(systeme(ici), "rita-645")))
                .containsExactly(deces, finDuSuivi);
        assertThat(sous(ailleurs, () -> suspensions().enVigueurDuCompte(systeme(ailleurs), "rita-645")))
                .singleElement().satisfies(seule -> assertThat(seule.etablissement()).isEqualTo(ailleurs));
    }

    @Test
    @DisplayName("le suivi d'une fiche : jamais suivie, la clôture du dernier épisode, ou un épisode ouvert")
    default void suiviDeLaFiche() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantUsager rita = usager(ici);
        assertThat(sous(ici, () -> suivis().suiviDe(systeme(ici), rita))).isEqualTo(SuiviDeLaFiche.jamaisSuivie());

        episode(ici, rita, "TERMINE_COMME_PREVU", LE.minusSeconds(86_400L * 40));
        UUID dernier = episode(ici, rita, "RETRAIT_VOLONTAIRE", LE.minusSeconds(86_400L * 31));
        assertThat(sous(ici, () -> suivis().suiviDe(systeme(ici), rita))).isEqualTo(new SuiviDeLaFiche(false,
                Optional.of(new SuiviDeLaFiche.Cloture(dernier, LE.minusSeconds(86_400L * 31)))));
        assertThat(sous(ailleurs, () -> suivis().suiviDe(systeme(ailleurs), rita)))
                .isEqualTo(SuiviDeLaFiche.jamaisSuivie());

        episode(ici, rita, "ACTIF", null);
        assertThat(sous(ici, () -> suivis().suiviDe(systeme(ici), rita)).ouvert()).isTrue();
    }
}
