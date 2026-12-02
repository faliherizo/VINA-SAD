package ca.vinaitsolution.telesoin.application.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.organisation.ParametresDesLieux;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.organisation.CibleDeSurcharge;
import ca.vinaitsolution.telesoin.domain.organisation.DepotSurchargesDeParametres;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.SurchargeDeParametre;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.planification.ReglesDeTravail;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-583 (ADR-0185) — les règles de travail d'une occurrence se lisent au lieu de son équipe : la surcharge de son
 * unité l'emporte sur l'établissement; une équipe sans unité connue lit l'établissement; zéro, pas de règle.
 */
@DisplayName("Règles de travail des lieux (US-583)")
class ReglesDeTravailDesLieuxTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneId.of("America/Toronto"));
    private static final String MODULE = RegleDesConflitsDeLEtablissement.MODULE;

    @Test
    @DisplayName("l'unité de l'équipe surcharge l'établissement; ailleurs, la valeur de l'établissement")
    void parLieu() {
        CatalogueDesModules catalogue = CatalogueDesModules.constituer(List.of(DescripteurDeModule.declarer(MODULE,
                "1", Set.of(), Set.of("planification"), false).avecParametres(
                ChampDeConfiguration.entier(ReglesDeTravailDesLieux.REPOS_MINIMAL, 0, 48, 0),
                ChampDeConfiguration.entier(ReglesDeTravailDesLieux.HEURES_PAR_JOUR, 0, 24, 0),
                ChampDeConfiguration.entier(ReglesDeTravailDesLieux.HEURES_PAR_SEMAINE, 0, 168, 0))
                .localisables(ReglesDeTravailDesLieux.HEURES_PAR_JOUR)));
        ParametresDEssai valeurs = new ParametresDEssai(HORLOGE).avec(ICI, MODULE,
                ReglesDeTravailDesLieux.HEURES_PAR_SEMAINE, "40");
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        IdentifiantEquipe deLUnite = new IdentifiantEquipe(UUID.randomUUID());
        IdentifiantEquipe ailleurs = new IdentifiantEquipe(UUID.randomUUID());
        organisation.enregistrerEquipe(Equipe.constituer(deLUnite, ICI, "UNITE-1", "Nuit", Set.of("inf.a")));
        organisation.enregistrerEquipe(Equipe.constituer(ailleurs, ICI, "INCONNUE", "Jour", Set.of("inf.b")));
        organisation.enregistrerPointDeService(new PointDeService("UNITE-1", ICI, "TERR-1", "CLSC de nuit", null));
        DepotSurchargesDeParametres surcharges = new DepotSurchargesDeParametres() {
            @Override
            public List<SurchargeDeParametre> historique(IdentifiantEtablissement etablissement, CleDeModule module) {
                return List.of(new SurchargeDeParametre(CibleDeSurcharge.unite("UNITE-1"), module,
                        ReglesDeTravailDesLieux.HEURES_PAR_JOUR, Optional.of("10"), LocalDate.of(2026, 1, 1), "admin",
                        MAINTENANT));
            }

            @Override
            public void ajouter(IdentifiantEtablissement etablissement, SurchargeDeParametre surcharge) {
                // Lecture seule pour cet essai.
            }
        };
        ReglesDeTravailDesLieux lieux = new ReglesDeTravailDesLieux(new ParametresDesLieux(
                new ParametresDEtablissement(catalogue, valeurs, HORLOGE), catalogue, surcharges), organisation);
        ContexteAutorisation contexte = ContexteAutorisation.systeme(ICI);

        ReglesDeTravail unite = lieux.pour(contexte, deLUnite);
        assertThat(unite.maximumParJour()).contains(Duration.ofHours(10));
        assertThat(unite.maximumParSemaine()).contains(Duration.ofHours(40));
        assertThat(unite.reposMinimal()).isEmpty();
        ReglesDeTravail etablissement = lieux.pour(contexte, ailleurs);
        assertThat(etablissement.maximumParJour()).isEmpty();
        assertThat(etablissement.maximumParSemaine()).contains(Duration.ofHours(40));
        assertThat(lieux.pour(contexte, new IdentifiantEquipe(UUID.randomUUID())).maximumParSemaine())
                .as("équipe inconnue : l'établissement").contains(Duration.ofHours(40));
        assertThat(ReglesDeTravailEnVigueur.aucune().pour(contexte, deLUnite).sontVides()).isTrue();
    }
}
