package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.demande.ChangementDePriorite;
import ca.vinaitsolution.telesoin.domain.demande.DepotListesDAttente;
import ca.vinaitsolution.telesoin.domain.demande.InscriptionEnListeDAttente;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotListesDAttente} (critère 2.5; ADR-0229), joué sur chaque SGBD : une inscription se
 * relit, change de priorité et sort; l'historique ne reçoit que les changements nouveaux; la liste d'un service est
 * rangée par le rang de la priorité puis par ancienneté, découpée en pages sans répétition ni oubli, bornée à la
 * portée; rien ne franchit l'établissement.
 */
public interface ContratDuDepotDesListesDAttente extends BaseDuContratJpa {

    Instant LE = Instant.parse("2026-11-02T13:00:00Z");

    /** Le dépôt de l'application démarrée. */
    DepotListesDAttente depotDesListesDAttente();

    private DepotListesDAttente depot() {
        return sousLaPortee(DepotListesDAttente.class, depotDesListesDAttente());
    }

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    /** Le service d'une liste et ses trois priorités : urgente (rang 1), régulière (rang 2), sans rang. */
    record Service(IdentifiantEtablissement etablissement, IdentifiantValeur service, IdentifiantValeur urgente,
                   IdentifiantValeur reguliere, IdentifiantValeur sansRang, IdentifiantValeur provenance) {
    }

    private Service service(IdentifiantEtablissement ici) {
        return new Service(ici, valeurDeReferentiel(ici, "service-offert", null),
                valeurDeReferentiel(ici, "priorite-de-demande", 1), valeurDeReferentiel(ici, "priorite-de-demande", 2),
                valeurDeReferentiel(ici, "priorite-de-demande", null),
                valeurDeReferentiel(ici, "provenance-de-demande", null));
    }

    /** Une demande reçue de ce service, inscrite sur sa liste à cette heure, sous cette priorité et cette équipe. */
    private InscriptionEnListeDAttente inscrite(Service s, IdentifiantValeur priorite, IdentifiantEquipe equipe,
                                                int heure) {
        UUID demande = UUID.randomUUID();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        jdbcDeLApplication().update("insert into demande_service (identifiant, etablissement, usager_id, "
                        + "service_valeur_id, provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, "
                        + "nature, version_du_cycle) values (?, ?, ?, ?, ?, ?, 'Soins de plaie', ?, ?, 'RECUE', "
                        + "'NOUVELLE', 1)", dialecte().versBase(demande), s.etablissement().code(),
                dialecte().versBase(usager.valeur()), dialecte().versBase(s.service().valeur()),
                dialecte().versBase(s.provenance().valeur()), dialecte().versBase(priorite.valeur()),
                LocalDateTime.ofInstant(LE, ZoneOffset.UTC), dialecte().versBase(equipe.valeur()));
        InscriptionEnListeDAttente inscription = InscriptionEnListeDAttente.reconstituer(
                new InscriptionEnListeDAttente.Fiche(UUID.randomUUID(), demande, s.etablissement(), usager,
                        s.service(), equipe, LE.plusSeconds(3_600L * heure), "essai.inscription"), priorite, null);
        depot().enregistrer(inscription);
        return inscription;
    }

    @Test
    @DisplayName("une inscription se relit, change de priorité, puis sort; l'historique n'ajoute que le nouveau")
    default void cycleDUneInscription() {
        Service s = service(etablissementNeuf());
        InscriptionEnListeDAttente inscription = inscrite(s, s.reguliere(), new IdentifiantEquipe(UUID.randomUUID()), 1);
        UUID ligne = UUID.randomUUID();
        inscription.changerDePriorite(s.urgente(), "Aggravation",
                new ChangementDePriorite.Auteur(ligne, "essai.pilote", LE.plusSeconds(7_200)));

        depot().enregistrer(inscription);
        depot().enregistrer(inscription);

        InscriptionEnListeDAttente relue = depot().inscription(dans(s.etablissement()), inscription.identifiant())
                .orElseThrow();
        assertThat(relue.fiche()).isEqualTo(inscription.fiche());
        assertThat(relue.priorite()).isEqualTo(s.urgente());
        assertThat(depot().historique(dans(s.etablissement()), inscription.identifiant())).containsExactly(
                new ChangementDePriorite(ligne, s.reguliere(), s.urgente(), "essai.pilote", LE.plusSeconds(7_200),
                        "Aggravation"));

        relue.sortir(new InscriptionEnListeDAttente.Sortie("essai.pilote", LE.plusSeconds(9_000), "Prise en charge"));
        depot().enregistrer(relue);

        assertThat(depot().activeDe(dans(s.etablissement()), inscription.fiche().demande())).isEmpty();
        assertThat(depot().inscription(dans(s.etablissement()), inscription.identifiant()).orElseThrow().sortie())
                .contains(new InscriptionEnListeDAttente.Sortie("essai.pilote", LE.plusSeconds(9_000),
                        "Prise en charge"));
    }

    @Test
    @DisplayName("la liste se range par rang de priorité puis par ancienneté, en pages sans répétition ni oubli")
    default void listePagineeEtRangee() {
        Service s = service(etablissementNeuf());
        IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
        InscriptionEnListeDAttente sansRang = inscrite(s, s.sansRang(), equipe, 1);
        InscriptionEnListeDAttente reguliereRecente = inscrite(s, s.reguliere(), equipe, 4);
        InscriptionEnListeDAttente urgente = inscrite(s, s.urgente(), equipe, 5);
        InscriptionEnListeDAttente reguliereAncienne = inscrite(s, s.reguliere(), equipe, 2);
        InscriptionEnListeDAttente sortie = inscrite(s, s.urgente(), equipe, 0);
        sortie.sortir(new InscriptionEnListeDAttente.Sortie("essai", LE.plusSeconds(60_000), "Décès"));
        depot().enregistrer(sortie);

        List<UUID> lues = new java.util.ArrayList<>();
        for (int numero = 0; numero < 3; numero++) {
            Page<InscriptionEnListeDAttente> page = depot().liste(dans(s.etablissement()), s.service(),
                    PorteeDeLecture.toutLEtablissement(), new Pagination(numero, 2));
            assertThat(page.total()).isEqualTo(4);
            page.elements().forEach(element -> lues.add(element.identifiant()));
        }

        assertThat(lues).containsExactly(urgente.identifiant(), reguliereAncienne.identifiant(),
                reguliereRecente.identifiant(), sansRang.identifiant());
    }

    @Test
    @DisplayName("une portée limitée aux équipes ne lit que leurs inscriptions; sans équipe, rien")
    default void listeBorneeALaPortee() {
        Service s = service(etablissementNeuf());
        IdentifiantEquipe nord = new IdentifiantEquipe(UUID.randomUUID());
        InscriptionEnListeDAttente deNord = inscrite(s, s.urgente(), nord, 1);
        inscrite(s, s.urgente(), new IdentifiantEquipe(UUID.randomUUID()), 2);

        Page<InscriptionEnListeDAttente> page = depot().liste(dans(s.etablissement()), s.service(),
                PorteeDeLecture.equipes(Set.of(nord)), Pagination.premiere());

        assertThat(page.elements()).extracting(InscriptionEnListeDAttente::identifiant)
                .containsExactly(deNord.identifiant());
        assertThat(page.total()).isOne();
        assertThat(depot().liste(dans(s.etablissement()), s.service(), PorteeDeLecture.equipes(Set.of()),
                Pagination.premiere()).total()).isZero();
    }

    @Test
    @DisplayName("un autre établissement ne voit ni l'inscription, ni son historique, ni la liste")
    default void rienNeFranchitLEtablissement() {
        Service s = service(etablissementNeuf());
        InscriptionEnListeDAttente inscription = inscrite(s, s.urgente(), new IdentifiantEquipe(UUID.randomUUID()), 1);
        IdentifiantEtablissement ailleurs = etablissementNeuf();

        assertThat(depot().inscription(dans(ailleurs), inscription.identifiant())).isEmpty();
        assertThat(depot().activeDe(dans(ailleurs), inscription.fiche().demande())).isEmpty();
        assertThat(depot().liste(dans(ailleurs), s.service(), PorteeDeLecture.toutLEtablissement(),
                Pagination.premiere()).total()).isZero();
        assertThat(depot().activeDe(dans(s.etablissement()), inscription.fiche().demande())).isPresent();
    }
}
