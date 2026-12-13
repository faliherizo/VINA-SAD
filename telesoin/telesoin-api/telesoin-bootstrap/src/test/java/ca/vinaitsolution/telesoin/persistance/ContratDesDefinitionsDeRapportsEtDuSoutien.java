package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.analytique.AgregatDeMesure;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.DepotRapportsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.DepotTableauxDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.GranulariteDeRegroupement;
import ca.vinaitsolution.telesoin.domain.analytique.MesureDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RapportAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.RegroupementDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.TableauDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.TuileDeTableau;
import ca.vinaitsolution.telesoin.domain.analytique.TypeDeGraphique;
import ca.vinaitsolution.telesoin.domain.dictionnaire.Correspondance;
import ca.vinaitsolution.telesoin.domain.dictionnaire.DepotDictionnaire;
import ca.vinaitsolution.telesoin.domain.dictionnaire.EntreeDuDictionnaire;
import ca.vinaitsolution.telesoin.domain.dictionnaire.PeriodeDeValidite;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.AffichageDuRapport;
import ca.vinaitsolution.telesoin.domain.rapport.DepotVuesEnregistrees;
import ca.vinaitsolution.telesoin.domain.rapport.FiltreDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import ca.vinaitsolution.telesoin.domain.rapport.SensDuTri;
import ca.vinaitsolution.telesoin.domain.rapport.TriDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import ca.vinaitsolution.telesoin.domain.rapport.VueEnregistree;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.soutien.AccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DemandeDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DepotAccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.RegistreDesActesDeSoutien;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des dépôts des définitions de rapports et du soutien portés en JPA au lot h-10 (US-609-h10, ADR-0229) —
 * dictionnaire des interventions, rapports construits, tableaux de bord, vues enregistrées, accès de soutien et actes
 * faits sous eux —, joué sur chaque SGBD, chaque appel sous la portée de l'établissement qu'il vise : chaque écrit se
 * relit à l'identique et dans son ordre; seul ce qui doit changer se réécrit; deux décisions simultanées sur un même
 * accès n'en gardent qu'une, l'autre refusée sans erreur de base; rien ne franchit l'établissement.
 */
public interface ContratDesDefinitionsDeRapportsEtDuSoutien extends BaseDuContratJpa {

    /** Un instant de référence, à la microseconde : la précision des deux SGBD. */
    Instant LE = Instant.parse("2026-12-13T15:00:00.123456Z");

    DepotDictionnaire depotDuDictionnaire();

    DepotRapportsAnalytiques depotDesRapportsAnalytiques();

    DepotTableauxDeBord depotDesTableauxDeBord();

    DepotVuesEnregistrees depotDesVuesEnregistrees();

    DepotAccesDeSoutien depotDesAccesDeSoutien();

    RegistreDesActesDeSoutien registreDesActesDeSoutien();

    @Test
    @DisplayName("dictionnaire : une fiche se redéfinit; une correspondance garde son code et ne change que par sa fin "
            + "ou son retrait; rangées par type, puis par début et code")
    default void dictionnaire() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotDictionnaire depot = sousLaPortee(DepotDictionnaire.class, depotDuDictionnaire());
        IdentifiantValeur visite = valeurDeReferentiel(ici, "type-d-intervention", null);
        IdentifiantValeur soins = valeurDeReferentiel(ici, "service-offert", null);
        IdentifiantValeur minutes = valeurDeReferentiel(ici, "unite-de-mesure", null);
        IdentifiantValeur nomenclature = valeurDeReferentiel(ici, "nomenclature-externe", null);
        PeriodeDeValidite depuis2027 = PeriodeDeValidite.depuis(LocalDate.of(2027, 1, 1));
        EntreeDuDictionnaire service = EntreeDuDictionnaire.nouvelle(UUID.randomUUID(), ici, "service-offert", soins,
                new EntreeDuDictionnaire.Definition("Soins infirmiers à domicile", null, null, depuis2027), "admin",
                LE);
        Correspondance plus = new Correspondance(UUID.randomUUID(), nomenclature, "B-200", null,
                PeriodeDeValidite.depuis(LocalDate.of(2027, 3, 1)), "admin", LE.plusSeconds(1));
        Correspondance moins = new Correspondance(UUID.randomUUID(), nomenclature, "A-100", "Visite",
                new PeriodeDeValidite(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 3, 1)), "admin", LE);
        EntreeDuDictionnaire intervention = new EntreeDuDictionnaire(UUID.randomUUID(), ici, "type-d-intervention",
                visite, new EntreeDuDictionnaire.Definition("Visite à domicile", minutes, 45, depuis2027),
                List.of(plus, moins), "admin", LE.plusSeconds(1));
        depot.enregistrer(service);
        depot.enregistrer(intervention);

        EntreeDuDictionnaire attendue = new EntreeDuDictionnaire(intervention.identifiant(), ici, "type-d-intervention",
                visite, intervention.definition(), List.of(moins, plus), "admin", LE.plusSeconds(1));
        assertThat(depot.entrees(ici)).containsExactly(service, attendue);
        assertThat(depot.entree(ici, visite)).contains(attendue);

        Correspondance fermee = new Correspondance(plus.identifiant(), nomenclature, "C-REECRIT", "Réécrit",
                new PeriodeDeValidite(plus.validite().du(), LocalDate.of(2027, 6, 1)), "intrus", LE.plusSeconds(9),
                new Correspondance.Retrait("admin", LE.plusSeconds(5)));
        EntreeDuDictionnaire redefinie = new EntreeDuDictionnaire(intervention.identifiant(), ici,
                "type-d-intervention", visite, new EntreeDuDictionnaire.Definition("Visite infirmière", null, null,
                new PeriodeDeValidite(LocalDate.of(2027, 1, 1), LocalDate.of(2028, 1, 1))), List.of(moins, fermee),
                "admin.b", LE.plusSeconds(5));
        depot.enregistrer(redefinie);

        Correspondance relue = new Correspondance(plus.identifiant(), nomenclature, "B-200", null,
                fermee.validite(), "admin", LE.plusSeconds(1), fermee.retrait());
        assertThat(depot.entree(ici, visite)).contains(new EntreeDuDictionnaire(intervention.identifiant(), ici,
                "type-d-intervention", visite, redefinie.definition(), List.of(moins, relue), "admin.b",
                LE.plusSeconds(5)));
        assertThat(depot.entree(ici, new IdentifiantValeur(UUID.randomUUID()))).isEmpty();
        assertThat(depot.entrees(ailleurs)).isEmpty();
        assertThat(depot.entree(ailleurs, visite)).isEmpty();
    }

    private static DefinitionDeRapport definition(String colonne) {
        return new DefinitionDeRapport("demandes", List.of("etat", colonne),
                List.of(new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.EGAL, "FERMEE")), true);
    }

    @Test
    @DisplayName("rapports construits : colonnes et filtres relus à l'identique; les siens d'abord puis par nom; nom "
            + "pris; suppression bornée à l'établissement")
    default void rapportsAnalytiques() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotRapportsAnalytiques depot = sousLaPortee(DepotRapportsAnalytiques.class, depotDesRapportsAnalytiques());
        RapportAnalytique zeta = new RapportAnalytique(UUID.randomUUID(), ici, "louise", "zeta", definition("service"),
                PorteeDuPartage.PERSONNELLE, LE, LE);
        RapportAnalytique alpha = new RapportAnalytique(UUID.randomUUID(), ici, "paul", "Alpha", definition("priorite"),
                PorteeDuPartage.ETABLISSEMENT, LE, LE);
        RapportAnalytique cache = new RapportAnalytique(UUID.randomUUID(), ici, "paul", "Beta", definition("etat2"),
                PorteeDuPartage.PERSONNELLE, LE, LE);
        RapportAnalytique voisin = new RapportAnalytique(UUID.randomUUID(), ailleurs, "louise", "Voisin",
                definition("service"), PorteeDuPartage.ETABLISSEMENT, LE, LE);
        List.of(zeta, alpha, cache, voisin).forEach(depot::enregistrer);
        RapportAnalytique modifie = new RapportAnalytique(zeta.identifiant(), ici, "intrus", "Zeta",
                new DefinitionDeRapport("occurrences", List.of("jour"), List.of(), false),
                PorteeDuPartage.ETABLISSEMENT, LE.plusSeconds(60), LE.plusSeconds(60));
        depot.enregistrer(modifie);

        RapportAnalytique zetaRelu = new RapportAnalytique(zeta.identifiant(), ici, "louise", "Zeta",
                modifie.definition(), PorteeDuPartage.ETABLISSEMENT, LE, LE.plusSeconds(60));
        assertThat(depot.rapport(ici, zeta.identifiant())).contains(zetaRelu);
        assertThat(depot.visibles(ici, "louise")).containsExactly(zetaRelu, alpha);
        assertThat(depot.visibles(ici, "paul")).containsExactly(alpha, cache, zetaRelu);
        assertThat(depot.nomPris(ici, "louise", "Zeta", null)).isTrue();
        assertThat(depot.nomPris(ici, "louise", "Zeta", zeta.identifiant())).isFalse();
        assertThat(depot.nomPris(ici, "louise", "zeta", null)).as("la casse compte").isFalse();
        assertThat(depot.rapport(ailleurs, zeta.identifiant())).isEmpty();

        depot.supprimer(ailleurs, zeta.identifiant());
        assertThat(depot.rapport(ici, zeta.identifiant())).as("supprimé depuis un autre établissement").isPresent();
        depot.supprimer(ici, zeta.identifiant());
        assertThat(depot.rapport(ici, zeta.identifiant())).isEmpty();
        assertThat(depot.visibles(ailleurs, "louise")).containsExactly(voisin);
    }

    private static TuileDeTableau tuile(String titre) {
        return new TuileDeTableau(titre, new DefinitionDeGraphique("demandes", TypeDeGraphique.LIGNES,
                new MesureDeGraphique(AgregatDeMesure.MOYENNE, "heures"),
                new RegroupementDeGraphique("recue_a", GranulariteDeRegroupement.MOIS),
                List.of(new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.EGAL, "FERMEE"))));
    }

    @Test
    @DisplayName("tableaux de bord : douze tuiles relues à l'identique; les siens d'abord; suppression bornée")
    default void tableauxDeBord() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotTableauxDeBord depot = sousLaPortee(DepotTableauxDeBord.class, depotDesTableauxDeBord());
        List<TuileDeTableau> douze = IntStream.range(0, TableauDeBord.TUILES_AU_PLUS)
                .mapToObj(rang -> tuile("Délai moyen « " + rang + " » — é")).toList();
        TableauDeBord suivi = new TableauDeBord(UUID.randomUUID(), ici, "louise", "Suivi", douze,
                PorteeDuPartage.PERSONNELLE, LE, LE);
        TableauDeBord commun = new TableauDeBord(UUID.randomUUID(), ici, "paul", "Commun", List.of(new TuileDeTableau(
                "Demandes", new DefinitionDeGraphique("demandes", TypeDeGraphique.INDICATEUR, MesureDeGraphique.compte(),
                null, List.of()))), PorteeDuPartage.ETABLISSEMENT, LE, LE);
        depot.enregistrer(suivi);
        depot.enregistrer(commun);
        TableauDeBord partage = new TableauDeBord(suivi.identifiant(), ici, "intrus", "Suivi partagé",
                List.of(tuile("Une seule")), PorteeDuPartage.ETABLISSEMENT, LE.plusSeconds(1), LE.plusSeconds(30));
        TableauDeBord partageRelu = new TableauDeBord(suivi.identifiant(), ici, "louise", "Suivi partagé",
                List.of(tuile("Une seule")), PorteeDuPartage.ETABLISSEMENT, LE, LE.plusSeconds(30));

        assertThat(depot.tableau(ici, suivi.identifiant())).contains(suivi);
        depot.enregistrer(partage);
        assertThat(depot.tableau(ici, suivi.identifiant())).contains(partageRelu);
        assertThat(depot.visibles(ici, "paul")).containsExactly(commun, partageRelu);
        assertThat(depot.nomPris(ici, "paul", "Commun", UUID.randomUUID())).isTrue();
        assertThat(depot.tableau(ailleurs, suivi.identifiant())).isEmpty();
        assertThat(depot.visibles(ailleurs, "paul")).isEmpty();

        depot.supprimer(ailleurs, commun.identifiant());
        depot.supprimer(ici, suivi.identifiant());
        assertThat(depot.visibles(ici, "paul")).containsExactly(commun);
    }

    private static VueEnregistree vue(UUID identifiant, IdentifiantEtablissement ici, String proprietaire, String nom,
                                      AffichageDuRapport affichage, VueEnregistree.Partage partage, Instant modifiee) {
        return new VueEnregistree(identifiant, ici, proprietaire, new VueEnregistree.Parametres(nom, TypeRapport.ALERTES,
                30, null, affichage), partage, LE, modifiee);
    }

    @Test
    @DisplayName("vues enregistrées : filtres réécrits en bloc dans leur ordre; visibles par auteur, établissement ou "
            + "équipe; suppression bornée")
    default void vuesEnregistrees() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotVuesEnregistrees depot = sousLaPortee(DepotVuesEnregistrees.class, depotDesVuesEnregistrees());
        IdentifiantEquipe est = new IdentifiantEquipe(UUID.randomUUID());
        AffichageDuRapport troisFiltres = new AffichageDuRapport(List.of(
                new FiltreDeColonne("niveau", OperateurDeFiltre.EGAL, "URGENTE"),
                new FiltreDeColonne("generees", OperateurDeFiltre.AU_MOINS, "3"),
                new FiltreDeColonne("niveau", OperateurDeFiltre.CONTIENT, "U")),
                Optional.of(new TriDeColonne("generees", SensDuTri.DECROISSANT)));
        VueEnregistree siennes = vue(UUID.randomUUID(), ici, "louise", "Mes alertes", troisFiltres,
                VueEnregistree.Partage.personnel(), LE);
        VueEnregistree dEquipe = new VueEnregistree(UUID.randomUUID(), ici, "paul", new VueEnregistree.Parametres(
                "D'équipe", TypeRapport.ALERTES, 7, "t1", AffichageDuRapport.brut()),
                new VueEnregistree.Partage(PorteeDuPartage.EQUIPE, est), LE, LE);
        VueEnregistree autreEquipe = new VueEnregistree(UUID.randomUUID(), ici, "paul", new VueEnregistree.Parametres(
                "Autre équipe", TypeRapport.ALERTES, 7, null, AffichageDuRapport.brut()),
                new VueEnregistree.Partage(PorteeDuPartage.EQUIPE, new IdentifiantEquipe(UUID.randomUUID())), LE, LE);
        VueEnregistree commune = vue(UUID.randomUUID(), ici, "paul", "commune", AffichageDuRapport.brut(),
                new VueEnregistree.Partage(PorteeDuPartage.ETABLISSEMENT, null), LE);
        VueEnregistree voisine = vue(UUID.randomUUID(), ailleurs, "louise", "Voisine", AffichageDuRapport.brut(),
                new VueEnregistree.Partage(PorteeDuPartage.ETABLISSEMENT, null), LE);
        List.of(siennes, dEquipe, autreEquipe, commune, voisine).forEach(depot::enregistrer);

        assertThat(depot.vue(ici, siennes.identifiant())).contains(siennes);
        assertThat(depot.visibles(ici, "louise", Set.of(est))).containsExactly(siennes, commune, dEquipe);
        assertThat(depot.visibles(ici, "louise", Set.of())).containsExactly(siennes, commune);

        AffichageDuRapport unFiltre = new AffichageDuRapport(List.of(
                new FiltreDeColonne("generees", OperateurDeFiltre.AU_PLUS, "9")), Optional.empty());
        VueEnregistree modifiee = vue(siennes.identifiant(), ici, "intrus", "Mes alertes urgentes", unFiltre,
                new VueEnregistree.Partage(PorteeDuPartage.EQUIPE, est), LE.plusSeconds(60));
        depot.enregistrer(modifiee);
        VueEnregistree modifieeRelue = vue(siennes.identifiant(), ici, "louise", "Mes alertes urgentes", unFiltre,
                new VueEnregistree.Partage(PorteeDuPartage.EQUIPE, est), LE.plusSeconds(60));
        assertThat(depot.vue(ici, siennes.identifiant())).contains(modifieeRelue);
        assertThat(depot.nomPris(ici, "louise", "Mes alertes urgentes", null)).isTrue();
        assertThat(depot.nomPris(ici, "louise", "Mes alertes urgentes", siennes.identifiant())).isFalse();
        assertThat(depot.vue(ailleurs, siennes.identifiant())).isEmpty();
        assertThat(depot.visibles(ailleurs, "louise", Set.of(est))).containsExactly(voisine);

        depot.supprimer(ailleurs, siennes.identifiant());
        assertThat(depot.vue(ici, siennes.identifiant())).isPresent();
        depot.supprimer(ici, siennes.identifiant());
        assertThat(depot.vue(ici, siennes.identifiant())).isEmpty();
        assertThat(sous(ici, () -> jdbcDeLApplication().queryForObject(
                "select count(*) from vue_de_rapport_filtre where vue_id = ?", Integer.class,
                dialecte().versBase(siennes.identifiant())))).as("filtres retirés avec la vue").isZero();
    }

    private AccesDeSoutien demander(IdentifiantEtablissement ici, String billet, Instant le) {
        AccesDeSoutien acces = AccesDeSoutien.demander(UUID.randomUUID(), ici, "soutien.h10",
                new DemandeDeSoutien("Diagnostic", billet, Set.of(PorteeDuSoutien.CONFIGURATION,
                        PorteeDuSoutien.JOURNAL), 3), 8, le);
        depotDesAccesDeSoutien().demander(acces);
        return acces;
    }

    /*
     * Les accès de soutien sont écrits et listés sous la portée de l'établissement visé; acces et tous, qui ne nomment
     * aucun établissement, se lisent au fil de l'essai, comme le soutien de la plateforme les lit.
     */
    @Test
    @DisplayName("soutien : accès, portées, décisions et actes relus à l'identique, le plus récent d'abord; une "
            + "décision déjà prise à son rang est refusée; rien ne franchit l'établissement")
    default void accesDeSoutien() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotAccesDeSoutien depot = depotDesAccesDeSoutien();
        DepotAccesDeSoutien sousPortee = sousLaPortee(DepotAccesDeSoutien.class, depot);
        RegistreDesActesDeSoutien actes = sousLaPortee(RegistreDesActesDeSoutien.class, registreDesActesDeSoutien());
        AccesDeSoutien ancien = demander(ici, "BIL-1", LE);
        AccesDeSoutien recent = demander(ici, "BIL-2", LE.plusSeconds(60));
        AccesDeSoutien voisin = demander(ailleurs, "BIL-3", LE.plusSeconds(120));
        AccesDeSoutien approuve = ancien.approuver("admin.h10", 2, LE.plusSeconds(10));
        sousPortee.decider(approuve);
        AccesDeSoutien revoque = approuve.revoquer("admin.h10", "Diagnostic terminé", LE.plusSeconds(20));
        sousPortee.decider(revoque);
        Instant premier = LE.plusSeconds(12);
        UUID acte1 = UUID.randomUUID();
        UUID acte2 = UUID.randomUUID();
        actes.consigner(approuve.utiliser(acte1, "soutien.h10", PorteeDuSoutien.JOURNAL, premier));
        actes.consigner(approuve.utiliser(acte2, "soutien.h10", PorteeDuSoutien.CONFIGURATION, premier.plusSeconds(1)));

        AccesDeSoutien relu = depot.acces(ancien.identifiant()).orElseThrow();
        assertThat(relu.etablissement()).isEqualTo(ici);
        assertThat(relu.demandeur()).isEqualTo("soutien.h10");
        assertThat(relu.demande()).isEqualTo(ancien.demande());
        assertThat(relu.demandeLe()).isEqualTo(LE);
        assertThat(relu.decisions()).isEqualTo(revoque.decisions());
        assertThat(depot.acces(UUID.randomUUID())).isEmpty();
        assertThat(sousPortee.de(ici)).extracting(AccesDeSoutien::identifiant)
                .containsExactly(recent.identifiant(), ancien.identifiant());
        assertThat(depot.tous()).extracting(AccesDeSoutien::identifiant)
                .containsSubsequence(voisin.identifiant(), recent.identifiant(), ancien.identifiant());
        assertThat(actes.de(ici, ancien.identifiant())).extracting(acte -> acte.identifiant())
                .containsExactly(acte2, acte1);
        assertThat(actes.de(ici, ancien.identifiant()).getLast().portee()).isEqualTo(PorteeDuSoutien.JOURNAL);
        assertThat(actes.de(ailleurs, ancien.identifiant())).isEmpty();

        assertThatThrownBy(() -> sousPortee.decider(recent)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("aucune décision");
        AccesDeSoutien refuse = recent.refuser("admin.a", "Non", LE.plusSeconds(70));
        sousPortee.decider(refuse);
        assertThatThrownBy(() -> sousPortee.decider(recent.approuver("admin.b", null, LE.plusSeconds(71))))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("autre personne");
        assertThat(depot.acces(recent.identifiant()).orElseThrow().decisions()).isEqualTo(refuse.decisions());
    }

    @Test
    @DisplayName("soutien : de quatre décisions simultanées sur un même accès, une seule s'inscrit; les autres sont "
            + "refusées comme décidées par une autre personne")
    default void decisionsSimultanees() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        AccesDeSoutien demande = demander(ici, "BIL-4", LE);
        DepotAccesDeSoutien depot = sousLaPortee(DepotAccesDeSoutien.class, depotDesAccesDeSoutien());
        CyclicBarrier depart = new CyclicBarrier(4);
        List<Throwable> refus = Collections.synchronizedList(new ArrayList<>());
        List<CompletableFuture<Void>> fils = IntStream.range(0, 4).mapToObj(rang -> CompletableFuture.runAsync(() -> {
            try {
                depart.await();
                depot.decider(demande.approuver("admin." + rang, null, LE.plusSeconds(rang + 1L)));
            } catch (RegleMetierViolee refuse) {
                refus.add(refuse);
            } catch (Exception inattendue) {
                throw new IllegalStateException(inattendue);
            }
        })).toList();
        CompletableFuture.allOf(fils.toArray(CompletableFuture[]::new)).get();

        assertThat(refus).hasSize(3).allSatisfy(refuse -> assertThat(refuse).hasMessageContaining("autre personne"));
        assertThat(depotDesAccesDeSoutien().acces(demande.identifiant()).orElseThrow().decisions()).hasSize(1);
    }
}
