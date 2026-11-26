package ca.vinaitsolution.telesoin.application.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.GrillesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PartenairesEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.FicheDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Responsable;
import ca.vinaitsolution.telesoin.domain.partenaire.StatutDuPartenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Versions et prestataire inconnu, que les scénarios US-469 ne disent pas. */
@DisplayName("Importer les grilles tarifaires (US-469)")
class ImporterLesGrillesTarifairesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant LE = Instant.parse("2027-01-02T15:00:00Z");
    private static final IdentifiantValeur AIDE = new IdentifiantValeur(UUID.randomUUID());
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));

    @Test
    @DisplayName("les versions se lisent la plus récente d'abord, avec leur empreinte; un prestataire inconnu est dit")
    void versions() {
        PartenairesEnMemoire.Partenaires partenaires = new PartenairesEnMemoire.Partenaires();
        UUID eesad = UUID.randomUUID();
        Coordonnees coordonnees = new Coordonnees("1, rue A", "418-555-0101", "a@b.ca");
        partenaires.inscrire(Partenaire.inscrire(eesad, ICI, new FicheDuPartenaire("EÉSAD", new IdentifiantValeur(
                UUID.randomUUID()), coordonnees, Set.of("g"), Set.of(AIDE), Optional.empty(), List.of(new Responsable(
                "Julie", "Directrice", coordonnees)), StatutDuPartenaire.ACTIF, null), "pil", LE));
        for (String reference : List.of("E-1", "E-1")) {
            partenaires.inscrireUneEntente(new EntenteDePartenariat(UUID.randomUUID(), eesad, ICI, reference,
                    Set.of(AIDE), LocalDate.of(2027, 1, 1), Optional.empty(), "pil", LE));
        }
        ImporterLesGrillesTarifaires importer = new ImporterLesGrillesTarifaires(
                new ImporterLesGrillesTarifaires.Registres(new GrillesEnMemoire(), partenaires,
                        etablissement -> Map.of("AIDE", AIDE)), Clock.fixed(LE, ZoneOffset.UTC), UUID::randomUUID);
        String grille = "reference;service;unite;prix;du;au\nE-1;AIDE;HEURE;45;2027-01-01;\n";
        importer.mettreEnVigueur(PILOTE, eesad, new ImporterLesGrillesTarifaires.Fichier(grille, "Première"));
        importer.mettreEnVigueur(PILOTE, eesad, new ImporterLesGrillesTarifaires.Fichier(grille, "Seconde"));
        assertThat(importer.versions(PILOTE, eesad)).extracting(ImporterLesGrillesTarifaires.VueGrille::numero)
                .containsExactly(2, 1);
        assertThat(importer.versions(PILOTE, eesad).getFirst().empreinte())
                .isEqualTo(ImporterLesGrillesTarifaires.empreinte(grille)).hasSize(64);
        assertThatThrownBy(() -> importer.versions(PILOTE, UUID.randomUUID()))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("l'empreinte d'une grille est son SHA-256; un algorithme absent de la JVM se dit, sans empreinte fausse")
    void empreinte() {
        assertThat(ImporterLesGrillesTarifaires.empreinte("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assertThatThrownBy(() -> ImporterLesGrillesTarifaires.condenser("SHA-INCONNU", "abc"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SHA-INCONNU")
                .hasCauseInstanceOf(java.security.NoSuchAlgorithmException.class);
    }
}
