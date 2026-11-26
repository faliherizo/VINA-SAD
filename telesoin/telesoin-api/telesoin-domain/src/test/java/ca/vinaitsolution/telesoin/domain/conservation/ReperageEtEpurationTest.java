package ca.vinaitsolution.telesoin.domain.conservation;

import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.DOSSIER;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.ICI;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.JOURNAL;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.MAINTENANT;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.consignation;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.dossier;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.journal;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.termes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Devis 16.19 (ADR-0036) — repérage de l'échu, propositions, décisions et rapports. */
@DisplayName("Repérage de l'échu et épuration (ADR-0036)")
class ReperageEtEpurationTest {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 19);
    private static final ZoneId ZONE = ZoneId.of("America/Toronto");

    private final List<RegleDeConservation> regles = new ArrayList<>();
    private final List<GelDeConservation> gels = new ArrayList<>();
    private final List<FaitsDeLUsager> usagers = new ArrayList<>();
    private List<CategorieDeConservation> categories = List.of(dossier(), journal());

    private void regle(CategorieDeConservation categorie, DureeDeConservation duree, PointDeDepart depart) {
        regles.add(new CalendrierDeConservation(regles).consigner(categorie,
                termes(duree, depart, LocalDate.of(2020, 1, 1)), consignation("admin.a")));
    }

    private UUID inscritLe(LocalDate jour) {
        UUID usager = UUID.randomUUID();
        Instant instant = jour.atStartOfDay(ZoneOffset.UTC).plusHours(12).toInstant();
        usagers.add(new FaitsDeLUsager(usager, instant, instant, Optional.empty()));
        return usager;
    }

    private Reperage reperer() {
        return RepereurDEcheances.reperer(new SituationDeLaConservation(new CalendrierDeConservation(regles), categories,
                gels, usagers, AUJOURDHUI, ZONE));
    }

    private GelDeConservation gelDe(UUID usager) {
        return GelDeConservation.surLUsager(UUID.randomUUID(), ICI, usager,
                new ActeDeGel("Plainte", "Commissaire aux plaintes", "admin.a", MAINTENANT));
    }

    @Nested
    @DisplayName("Dossiers")
    class Dossiers {

        @Test
        @DisplayName("CE-01 : sans durée fixée, rien n'est proposé, et la raison le dit")
        void aFixer() {
            inscritLe(LocalDate.of(2000, 1, 1));
            Reperage reperage = reperer();
            assertThat(reperage.dossiers()).isEmpty();
            assertThat(reperage.raisons()).anyMatch(raison -> raison.contains("À fixer par l'établissement"));
            assertThat(reperage.journal()).isEmpty();
        }

        @Test
        @DisplayName("CE-02 et CE-03 : échu le lendemain de l'échéance; pas avant")
        void echu() {
            regle(dossier(), DureeDeConservation.enMois(24), PointDeDepart.INSCRIPTION);
            UUID ancien = inscritLe(LocalDate.of(2023, 11, 19));
            inscritLe(LocalDate.of(2025, 11, 19));
            inscritLe(LocalDate.of(2024, 11, 19));

            Reperage reperage = reperer();

            assertThat(reperage.dossiers()).singleElement().satisfies(element -> {
                assertThat(element.usager()).contains(ancien);
                assertThat(element.echeance()).isEqualTo(LocalDate.of(2025, 11, 19));
                assertThat(element.fondement()).contains("version 1", "24 mois", "Calendrier approuvé");
            });
            assertThat(reperage.dossierEchu(ancien)).isTrue();
            assertThat(reperage.dossierEchu(UUID.randomUUID())).isFalse();
        }

        @Test
        @DisplayName("CE-04, CE-05 : un gel actif retient le dossier; levé, il ne retient plus rien")
        void gel() {
            regle(dossier(), DureeDeConservation.enMois(24), PointDeDepart.INSCRIPTION);
            UUID usager = inscritLe(LocalDate.of(2020, 1, 1));
            GelDeConservation gel = gelDe(usager);
            gels.add(gel);

            Reperage retenu = reperer();
            assertThat(retenu.dossiers()).isEmpty();
            assertThat(retenu.raisons()).contains("1 dossier(s) échu(s) retenu(s) par un gel.");

            gels.set(0, gel.lever(new ActeDeGel("Plainte close", "Commissaire", "admin.b", MAINTENANT)));
            assertThat(reperer().dossiers()).hasSize(1);
        }

        @Test
        @DisplayName("CE-06 : le gel d'une catégorie retient tous ses dossiers")
        void gelDeCategorie() {
            regle(dossier(), DureeDeConservation.enMois(24), PointDeDepart.INSCRIPTION);
            inscritLe(LocalDate.of(2020, 1, 1));
            gels.add(GelDeConservation.surLaCategorie(UUID.randomUUID(), ICI, DOSSIER,
                    new ActeDeGel("Vérification", "Archiviste", "admin.a", MAINTENANT)));
            Reperage reperage = reperer();
            assertThat(reperage.dossiers()).isEmpty();
            assertThat(reperage.raisons()).anyMatch(raison -> raison.contains("est gelée"));
        }

        @Test
        @DisplayName("CE-07 : épisode encore ouvert (aucune fin) : la durée ne court pas")
        void episodeOuvert() {
            regle(dossier(), DureeDeConservation.enMois(12), PointDeDepart.FIN_DU_DERNIER_EPISODE);
            inscritLe(LocalDate.of(2020, 1, 1));
            UUID clos = UUID.randomUUID();
            Instant inscription = Instant.parse("2019-01-01T12:00:00Z");
            usagers.add(new FaitsDeLUsager(clos, inscription, inscription,
                    Optional.of(Instant.parse("2024-06-01T12:00:00Z"))));
            assertThat(reperer().dossiers()).singleElement()
                    .satisfies(element -> assertThat(element.usager()).contains(clos));
        }

        @Test
        @DisplayName("plusieurs catégories visent le dossier : la plus longue l'emporte")
        void laPlusLongue() {
            IdentifiantValeur autre = new IdentifiantValeur(UUID.randomUUID());
            CategorieDeConservation clinique = new CategorieDeConservation(autre, "Dossier clinique", true,
                    Optional.of(ObjetConserve.DOSSIER_DE_L_USAGER));
            categories = List.of(dossier(), clinique);
            regle(dossier(), DureeDeConservation.enMois(60), PointDeDepart.INSCRIPTION);
            regle(clinique, DureeDeConservation.enMois(12), PointDeDepart.INSCRIPTION);
            inscritLe(LocalDate.of(2023, 1, 1));
            UUID tresAncien = inscritLe(LocalDate.of(2020, 1, 1));
            assertThat(reperer().dossiers()).singleElement().satisfies(element -> {
                assertThat(element.usager()).contains(tresAncien);
                assertThat(element.echeance()).isEqualTo(LocalDate.of(2025, 1, 1));
            });
        }

        @Test
        @DisplayName("conservation permanente : rien n'est proposé; aucune catégorie : rien, et la raison le dit")
        void permanenteOuAucune() {
            regle(dossier(), DureeDeConservation.conservationPermanente(), PointDeDepart.INSCRIPTION);
            inscritLe(LocalDate.of(2000, 1, 1));
            assertThat(reperer().raisons()).anyMatch(raison -> raison.contains("Conservation permanente"));
            categories = List.of();
            assertThat(reperer().raisons()).anyMatch(raison -> raison.contains("Aucune catégorie active"));
            assertThat(reperer().dossiers()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Journal")
    class Journal {

        @Test
        @DisplayName("CE-09 : seuil à aujourd'hui moins la durée")
        void seuil() {
            regle(journal(), DureeDeConservation.enMois(13), PointDeDepart.DATE_DE_L_ENTREE);
            Reperage reperage = reperer();
            assertThat(reperage.journal()).hasValueSatisfying(seuil -> {
                assertThat(seuil.avant()).isEqualTo(LocalDate.of(2025, 10, 19));
                assertThat(seuil.fondement()).contains("13 mois");
            });
        }

        @Test
        @DisplayName("CE-10 : le gel d'un usager arrête l'épuration du journal à la première entrée qui le désigne")
        void gelDUnUsager() {
            regle(journal(), DureeDeConservation.enMois(12), PointDeDepart.DATE_DE_L_ENTREE);
            UUID gele = UUID.randomUUID();
            gels.add(gelDe(gele));
            Reperage reperage = reperer();
            assertThat(reperage.journal()).hasValueSatisfying(seuil -> assertThat(seuil.geles()).containsExactly(gele));
            assertThat(reperage.raisons()).anyMatch(raison -> raison.contains("jusqu'à la première entrée"));
        }

        @Test
        @DisplayName("US-471 : le gel d'une autre catégorie, qui ne désigne aucune entrée, suspend tout le journal")
        void gelDUneCategorie() {
            regle(journal(), DureeDeConservation.enMois(12), PointDeDepart.DATE_DE_L_ENTREE);
            gels.add(GelDeConservation.surLaCategorie(UUID.randomUUID(), ICI, new IdentifiantValeur(UUID.randomUUID()),
                    new ActeDeGel("Recours", "Contentieux", "admin.a", MAINTENANT)));
            Reperage reperage = reperer();
            assertThat(reperage.journal()).isEmpty();
            assertThat(reperage.raisons()).anyMatch(raison -> raison.contains("journal d'utilisation est donc suspendue"));
        }

        @Test
        @DisplayName("US-471 : levé, le gel d'une catégorie ne suspend plus le journal")
        void gelDUneCategorieLeve() {
            regle(journal(), DureeDeConservation.enMois(12), PointDeDepart.DATE_DE_L_ENTREE);
            gels.add(GelDeConservation.surLaCategorie(UUID.randomUUID(), ICI, new IdentifiantValeur(UUID.randomUUID()),
                    new ActeDeGel("Recours", "Contentieux", "admin.a", MAINTENANT))
                    .lever(new ActeDeGel("Recours clos", "Contentieux", "admin.b", MAINTENANT)));
            Reperage reperage = reperer();
            assertThat(reperage.journal()).isPresent();
            assertThat(reperage.raisons()).noneMatch(raison -> raison.contains("journal d'utilisation est donc suspendue"));
        }

        @Test
        @DisplayName("sans règle du journal, rien n'en est épuré")
        void sansRegle() {
            assertThat(reperer().journal()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Propositions, décisions, rapports")
    class Propositions {

        private final ElementDEpuration element = ElementDEpuration.dossier(UUID.randomUUID(), AUJOURDHUI, "version 1");

        private PropositionDEpuration proposition() {
            return PropositionDEpuration.proposer(consignation("admin.a"), List.of(element));
        }

        @Test
        @DisplayName("rien d'échu : aucune proposition")
        void vide() {
            assertThatThrownBy(() -> PropositionDEpuration.proposer(consignation("a"), List.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Rien n'est échu");
        }

        @Test
        @DisplayName("CE-12 : celle qui propose n'approuve pas")
        void memePersonne() {
            assertThatThrownBy(() -> proposition().approuver("admin.a", MAINTENANT, Optional.empty()))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("autre personne");
        }

        @Test
        @DisplayName("CE-13 : une autre personne approuve; l'approbation vise les usagers proposés et eux seuls")
        void approuvee() {
            EpurationApprouvee approbation = proposition().approuver("admin.b", MAINTENANT, Optional.of("  "));
            assertThat(approbation.proposition().situation()).isEqualTo(SituationDeLEpuration.APPROUVEE);
            assertThat(approbation.approuveePar()).isEqualTo("admin.b");
            assertThat(approbation.approuveeA()).isEqualTo(MAINTENANT);
            assertThat(approbation.etablissement()).isEqualTo(ICI);
            assertThat(approbation.vise(element.usager().orElseThrow())).isTrue();
            assertThat(approbation.vise(UUID.randomUUID())).isFalse();
            assertThat(approbation.donneePar()).contains("calendrier de conservation", "admin.b");
            assertThat(approbation.proposition().decision().orElseThrow().motif()).isEmpty();
        }

        @Test
        @DisplayName("CE-14, CE-15 : une décision unique; un refus motivé; aucune décision avant la proposition")
        void decisionUnique() {
            PropositionDEpuration refusee = proposition().refuser("admin.b", MAINTENANT, "Vérifier d'abord");
            assertThat(refusee.situation()).isEqualTo(SituationDeLEpuration.REFUSEE);
            assertThat(refusee.situation().libelle()).isEqualTo("Refusée");
            assertThatThrownBy(() -> refusee.approuver("admin.c", MAINTENANT, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà décidée");
            assertThatThrownBy(() -> proposition().refuser("admin.b", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("se motive");
            assertThatThrownBy(() -> proposition().refuser("admin.b", MAINTENANT.minusSeconds(1), "m"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("avant");
            assertThat(proposition().situation()).isEqualTo(SituationDeLEpuration.EN_ATTENTE);
        }

        @Test
        @DisplayName("une décision nomme qui, quand; son motif est borné")
        void decisionValide() {
            assertThatThrownBy(() -> new DecisionDEpuration(true, null, MAINTENANT, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionDEpuration(true, " ", MAINTENANT, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionDEpuration(true, "a", null, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionDEpuration(true, "a", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionDEpuration(true, "a", MAINTENANT, Optional.of("x".repeat(1001))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("1000");
            assertThatThrownBy(() -> new PropositionDEpuration(null, List.of(), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PropositionDEpuration(consignation("a"), null, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PropositionDEpuration(consignation("a"), List.of(), null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un élément : le dossier nomme son usager, le journal aucun; volume positif, fondement exigé")
        void elements() {
            ElementDEpuration journal = ElementDEpuration.journal(AUJOURDHUI, 42, "version 1");
            assertThat(journal.usager()).isEmpty();
            assertThat(journal.volume()).isEqualTo(42);
            assertThatThrownBy(() -> new ElementDEpuration(ObjetConserve.DOSSIER_DE_L_USAGER, Optional.empty(),
                    AUJOURDHUI, 1, "f")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDEpuration(ObjetConserve.JOURNAL_D_UTILISATION,
                    Optional.of(UUID.randomUUID()), AUJOURDHUI, 1, "f")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ElementDEpuration.journal(AUJOURDHUI, -1, "f"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ElementDEpuration.journal(AUJOURDHUI, 1, " "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ElementDEpuration.journal(AUJOURDHUI, 1, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ElementDEpuration.journal(null, 1, "f")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDEpuration(null, Optional.empty(), AUJOURDHUI, 1, "f"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDEpuration(ObjetConserve.JOURNAL_D_UTILISATION, null, AUJOURDHUI, 1,
                    "f")).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le rapport compte ses issues; il finit après avoir commencé")
        void rapport() {
            UUID instruction = UUID.randomUUID();
            RapportDEpuration rapport = new RapportDEpuration(UUID.randomUUID(), ICI, "admin.b", MAINTENANT,
                    MAINTENANT.plusSeconds(2), List.of(RapportDEpuration.Resultat.detruit(1, "fait", Optional.of(instruction), 12),
                    RapportDEpuration.Resultat.epargne(2, "gel"), RapportDEpuration.Resultat.echec(3, "annulé")));
            assertThat(rapport.compter(IssueDeLEpuration.DETRUIT)).isOne();
            assertThat(rapport.compter(IssueDeLEpuration.EPARGNE)).isOne();
            assertThat(rapport.compter(IssueDeLEpuration.ECHEC)).isOne();
            assertThat(IssueDeLEpuration.EPARGNE.libelle()).isEqualTo("Épargné");
            assertThat(rapport.resultats().getFirst().volume()).contains(12L);
            assertThatThrownBy(() -> new RapportDEpuration(UUID.randomUUID(), ICI, "a", MAINTENANT,
                    MAINTENANT.minusSeconds(1), List.of())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RapportDEpuration(null, ICI, "a", MAINTENANT, MAINTENANT, List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RapportDEpuration(UUID.randomUUID(), null, "a", MAINTENANT, MAINTENANT,
                    List.of())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RapportDEpuration(UUID.randomUUID(), ICI, null, MAINTENANT, MAINTENANT,
                    List.of())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RapportDEpuration(UUID.randomUUID(), ICI, "a", null, MAINTENANT, List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RapportDEpuration(UUID.randomUUID(), ICI, "a", MAINTENANT, null, List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RapportDEpuration(UUID.randomUUID(), ICI, "a", MAINTENANT, MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RapportDEpuration.Resultat(1, null, "d", Optional.empty(), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> RapportDEpuration.Resultat.epargne(1, " ")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> RapportDEpuration.Resultat.epargne(1, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RapportDEpuration.Resultat(1, IssueDeLEpuration.ECHEC, "d", null,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RapportDEpuration.Resultat(1, IssueDeLEpuration.ECHEC, "d", Optional.empty(),
                    null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("la situation du repérage exige tout ce qu'elle lit")
        void situationValide() {
            CalendrierDeConservation calendrier = new CalendrierDeConservation(List.of());
            assertThatThrownBy(() -> new SituationDeLaConservation(null, List.of(), List.of(), List.of(), AUJOURDHUI,
                    ZONE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SituationDeLaConservation(calendrier, null, List.of(), List.of(), AUJOURDHUI,
                    ZONE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SituationDeLaConservation(calendrier, List.of(), null, List.of(), AUJOURDHUI,
                    ZONE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SituationDeLaConservation(calendrier, List.of(), List.of(), null, AUJOURDHUI,
                    ZONE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SituationDeLaConservation(calendrier, List.of(), List.of(), List.of(), null,
                    ZONE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SituationDeLaConservation(calendrier, List.of(), List.of(), List.of(),
                    AUJOURDHUI, null)).isInstanceOf(RegleMetierViolee.class);
            assertThat(JOURNAL).isNotEqualTo(DOSSIER);
        }
    }
}
