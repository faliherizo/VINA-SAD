package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.demande.CategorieDeFile;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.NatureDeDemande;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotDemandes} (critères 2.1 à 2.3; ADR-0229), joué sur chaque SGBD : une demande se relit
 * telle qu'enregistrée, se met à jour sur place; l'historique n'ajoute que les lignes nouvelles, dans l'ordre; la
 * file se filtre par catégorie, service, territoire et portée, se range par rang de priorité, échéance et
 * réception, se découpe en pages sans répétition ni oubli; ses compteurs sont ceux de la file; rien ne franchit
 * l'établissement.
 */
public interface ContratDuDepotDesDemandes extends DemandesDuContratJpa {

    Instant MAINTENANT = RECUE.plusSeconds(86_400L * 3);

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return DemandesDuContratJpa.dans(etablissement);
    }

    private static DemandeDeService.Acte acte(int minutes) {
        return new DemandeDeService.Acte(UUID.randomUUID(), "essai.contrat", RECUE.plusSeconds(60L * minutes));
    }

    private static DepotDemandes.Critere critere(CategorieDeFile categorie, IdentifiantValeur service,
                                                 String territoire, Set<IdentifiantValeur> urgentes) {
        return new DepotDemandes.Critere(categorie, Optional.ofNullable(service), Optional.ofNullable(territoire),
                new DepotDemandes.Lecture(MAINTENANT, urgentes));
    }

    private List<UUID> file(Service s, DepotDemandes.Critere critere, PorteeDeLecture portee) {
        return demandes().file(dans(s.etablissement()), critere, portee, new Pagination(0, 50)).elements().stream()
                .map(DemandeDeService::identifiant).toList();
    }

    private static void assertMemeDemande(DemandeDeService lue, DemandeDeService attendue) {
        assertThat(lue.identifiant()).isEqualTo(attendue.identifiant());
        assertThat(lue.usager()).isEqualTo(attendue.usager());
        assertThat(lue.etablissement()).isEqualTo(attendue.etablissement());
        assertThat(lue.rattachements()).isEqualTo(attendue.rattachements());
        assertThat(lue.objet()).isEqualTo(attendue.objet());
        assertThat(lue.recueA()).isEqualTo(attendue.recueA());
        assertThat(lue.priorite()).isEqualTo(attendue.priorite());
        assertThat(lue.echeance()).isEqualTo(attendue.echeance());
        assertThat(lue.equipe()).isEqualTo(attendue.equipe());
        assertThat(lue.intervenant()).isEqualTo(attendue.intervenant());
        assertThat(lue.elementsManquants()).isEqualTo(attendue.elementsManquants());
        assertThat(lue.nature()).isEqualTo(attendue.nature());
        assertThat(lue.position()).isEqualTo(attendue.position());
        assertThat(lue.premiereInterventionA()).isEqualTo(attendue.premiereInterventionA());
        assertThat(lue.nouveauxEvenements()).isEmpty();
    }

    @Test
    @DisplayName("une demande se relit telle qu'enregistrée, se met à jour sur place; l'historique n'ajoute que le neuf")
    default void cycleDUneDemande() {
        Service s = service(etablissementNeuf());
        DemandeDeService demande = demande(s, new IdentifiantUsager(UUID.randomUUID()),
                Variante.de(s.reguliere(), new IdentifiantEquipe(UUID.randomUUID()), 1).territoire(" nord "));
        demande.assigner("inf.roy", null, acte(90));
        demandes().enregistrer(demande);
        demandes().enregistrer(demande);

        DemandeDeService relue = demandes().demande(dans(s.etablissement()), demande.identifiant()).orElseThrow();
        assertMemeDemande(relue, demande);
        relue.prioriser(s.urgente(), "Aggravation", acte(120));
        relue.reporter(RECUE.plusSeconds(86_400), "Délai du programme", acte(121));
        relue.completer("Ordonnance", acte(122));
        relue.declarerPremiereIntervention(RECUE.plusSeconds(7_800), acte(130));
        demandes().enregistrer(relue);

        assertMemeDemande(demandes().demande(dans(s.etablissement()), demande.identifiant()).orElseThrow(), relue);
        List<EvenementDeDemande> historique = demandes().historique(dans(s.etablissement()), demande.identifiant());
        List<EvenementDeDemande> attendu = new ArrayList<>(demande.nouveauxEvenements());
        attendu.addAll(relue.nouveauxEvenements());
        assertThat(historique).containsExactlyElementsOf(attendu);
        assertThat(historique).extracting(EvenementDeDemande::nature).startsWith(EvenementDeDemande.Nature.ASSIGNATION,
                EvenementDeDemande.Nature.PRIORISATION);
    }

    @Test
    @DisplayName("les demandes d'un usager se lisent ouvertes ou fermées, les plus récentes d'abord")
    default void demandesDeLUsager() {
        Service s = service(etablissementNeuf());
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
        DemandeDeService ancienne = demande(s, usager, Variante.de(s.urgente(), equipe, 1)
                .nature(NatureDeDemande.FERMEE));
        DemandeDeService recente = demande(s, usager, Variante.de(s.reguliere(), equipe, 5));
        demandes().enregistrer(ancienne);
        demandes().enregistrer(recente);
        recue(s, Variante.de(s.urgente(), equipe, 3));

        assertThat(demandes().deLUsager(dans(s.etablissement()), usager)).extracting(DemandeDeService::identifiant)
                .containsExactly(recente.identifiant(), ancienne.identifiant());
        assertThat(demandes().deLUsager(dans(s.etablissement()), new IdentifiantUsager(UUID.randomUUID()))).isEmpty();
    }

    @Test
    @DisplayName("la file se range par rang de priorité, échéance puis réception, en pages sans répétition ni oubli")
    default void fileRangeeEtPaginee() {
        Service s = service(etablissementNeuf());
        IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
        DemandeDeService sansRang = recue(s, Variante.de(s.sansRang(), equipe, 0));
        DemandeDeService reguliereSansEcheance = recue(s, Variante.de(s.reguliere(), equipe, 1));
        DemandeDeService reguliereEcheanceTardive = recue(s, Variante.de(s.reguliere(), equipe, 2)
                .echeance(RECUE.plusSeconds(86_400L * 9)));
        DemandeDeService reguliereEcheanceProche = recue(s, Variante.de(s.reguliere(), equipe, 3)
                .echeance(RECUE.plusSeconds(86_400L * 4)));
        DemandeDeService urgente = recue(s, Variante.de(s.urgente(), equipe, 4));
        recue(s, Variante.de(s.urgente(), equipe, 5).nature(NatureDeDemande.ANNULEE));

        List<UUID> lues = new ArrayList<>();
        for (int numero = 0; numero < 3; numero++) {
            Page<DemandeDeService> page = demandes().file(dans(s.etablissement()),
                    critere(CategorieDeFile.OUVERTES, null, null, Set.of()), PorteeDeLecture.toutLEtablissement(),
                    new Pagination(numero, 2));
            assertThat(page.total()).isEqualTo(5);
            page.elements().forEach(element -> lues.add(element.identifiant()));
        }

        assertThat(lues).containsExactly(urgente.identifiant(), reguliereEcheanceProche.identifiant(),
                reguliereEcheanceTardive.identifiant(), reguliereSansEcheance.identifiant(), sansRang.identifiant());
    }

    @Test
    @DisplayName("chaque catégorie, le service, le territoire et la portée filtrent la file; les compteurs suivent")
    default void categoriesEtCompteurs() {
        Service s = service(etablissementNeuf());
        IdentifiantEquipe nord = new IdentifiantEquipe(UUID.randomUUID());
        IdentifiantEquipe sud = new IdentifiantEquipe(UUID.randomUUID());
        DemandeDeService nouvelle = recue(s, Variante.de(s.reguliere(), nord, 1).territoire("NORD"));
        DemandeDeService urgente = recue(s, Variante.de(s.urgente(), sud, 2).nature(NatureDeDemande.EN_COURS));
        DemandeDeService enAttente = recue(s, Variante.de(s.reguliere(), nord, 3).nature(NatureDeDemande.EN_ATTENTE)
                .echeance(RECUE.plusSeconds(86_400)));
        DemandeDeService incomplete = demande(s, new IdentifiantUsager(UUID.randomUUID()),
                Variante.de(s.sansRang(), sud, 4).nature(NatureDeDemande.EN_COURS));
        incomplete.completer("Consentement", acte(300));
        incomplete.assigner("inf.allard", null, acte(301));
        demandes().enregistrer(incomplete);
        recue(s, Variante.de(s.urgente(), nord, 5).nature(NatureDeDemande.REFUSEE));
        Set<IdentifiantValeur> urgentes = Set.of(s.urgente());

        assertThat(file(s, critere(CategorieDeFile.NOUVELLES, null, null, urgentes), PorteeDeLecture.toutLEtablissement()))
                .containsExactly(nouvelle.identifiant());
        assertThat(file(s, critere(CategorieDeFile.URGENTES, null, null, urgentes), PorteeDeLecture.toutLEtablissement()))
                .containsExactly(urgente.identifiant());
        assertThat(file(s, critere(CategorieDeFile.URGENTES, null, null, Set.of()), PorteeDeLecture.toutLEtablissement()))
                .isEmpty();
        assertThat(file(s, critere(CategorieDeFile.INCOMPLETES, null, null, urgentes),
                PorteeDeLecture.toutLEtablissement())).containsExactly(incomplete.identifiant());
        assertThat(file(s, critere(CategorieDeFile.ASSIGNEES, null, null, urgentes), PorteeDeLecture.toutLEtablissement()))
                .containsExactly(incomplete.identifiant());
        assertThat(file(s, critere(CategorieDeFile.EN_ATTENTE, null, null, urgentes),
                PorteeDeLecture.toutLEtablissement())).containsExactly(enAttente.identifiant());
        assertThat(file(s, critere(CategorieDeFile.ECHUES, null, null, urgentes), PorteeDeLecture.toutLEtablissement()))
                .containsExactly(enAttente.identifiant());
        assertThat(file(s, critere(CategorieDeFile.OUVERTES, null, " nord", urgentes),
                PorteeDeLecture.toutLEtablissement())).containsExactly(nouvelle.identifiant());
        assertThat(file(s, critere(CategorieDeFile.OUVERTES, new IdentifiantValeur(UUID.randomUUID()), null, urgentes),
                PorteeDeLecture.toutLEtablissement())).isEmpty();
        assertThat(file(s, critere(CategorieDeFile.OUVERTES, s.service(), null, urgentes),
                PorteeDeLecture.equipes(Set.of(sud)))).containsExactlyInAnyOrder(urgente.identifiant(),
                incomplete.identifiant());
        assertThat(file(s, critere(CategorieDeFile.OUVERTES, null, null, urgentes), PorteeDeLecture.equipes(Set.of())))
                .isEmpty();

        assertThat(demandes().compteurs(dans(s.etablissement()), new DepotDemandes.Lecture(MAINTENANT, urgentes),
                PorteeDeLecture.toutLEtablissement())).isEqualTo(Map.of(CategorieDeFile.OUVERTES, 4L,
                CategorieDeFile.NOUVELLES, 1L, CategorieDeFile.URGENTES, 1L, CategorieDeFile.INCOMPLETES, 1L,
                CategorieDeFile.ASSIGNEES, 1L, CategorieDeFile.EN_ATTENTE, 1L, CategorieDeFile.ECHUES, 1L));
        assertThat(demandes().compteurs(dans(s.etablissement()), new DepotDemandes.Lecture(MAINTENANT, urgentes),
                PorteeDeLecture.equipes(Set.of(nord))).get(CategorieDeFile.OUVERTES)).isEqualTo(2L);
    }

    @Test
    @DisplayName("un autre établissement ne voit ni la demande, ni son historique, ni la file, ni les compteurs")
    default void rienNeFranchitLEtablissement() {
        Service s = service(etablissementNeuf());
        DemandeDeService demande = demande(s, new IdentifiantUsager(UUID.randomUUID()),
                Variante.de(s.urgente(), new IdentifiantEquipe(UUID.randomUUID()), 1));
        demande.assigner("inf.roy", null, acte(90));
        demandes().enregistrer(demande);
        IdentifiantEtablissement ailleurs = etablissementNeuf();

        assertThat(demandes().demande(dans(ailleurs), demande.identifiant())).isEmpty();
        assertThat(demandes().historique(dans(ailleurs), demande.identifiant())).isEmpty();
        assertThat(demandes().deLUsager(dans(ailleurs), demande.usager())).isEmpty();
        assertThat(demandes().file(dans(ailleurs), critere(CategorieDeFile.OUVERTES, null, null, Set.of()),
                PorteeDeLecture.toutLEtablissement(), Pagination.premiere()).total()).isZero();
        assertThat(demandes().compteurs(dans(ailleurs), new DepotDemandes.Lecture(MAINTENANT, Set.of()),
                PorteeDeLecture.toutLEtablissement())).containsEntry(CategorieDeFile.OUVERTES, 0L);
        assertThat(demandes().historique(dans(s.etablissement()), demande.identifiant())).hasSize(1);
    }
}
