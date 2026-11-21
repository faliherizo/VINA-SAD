package ca.vinaitsolution.telesoin.domain.bdd.continuite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.Geste;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.PerimetreDuTransfert;
import ca.vinaitsolution.telesoin.domain.continuite.Reprise;
import ca.vinaitsolution.telesoin.domain.continuite.SuspensionDesServices;
import ca.vinaitsolution.telesoin.domain.continuite.TransfertDeCharge;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.planification.Retrait;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Remplacement, suspension et transfert de charge » (US-420, CE-01 à CE-09), sur le domaine
 * seul. Aujourd'hui : le 23 novembre 2026; instants fixes, le domaine reçoit le temps.
 */
public class EtapesDeLaContinuite {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate AUJOURD_HUI = LocalDate.of(2026, 11, 23);
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(new UUID(2, 2));
    private static final IdentifiantUsager AUTRE = new IdentifiantUsager(new UUID(2, 3));
    private static final IdentifiantValeur SERVICE = new IdentifiantValeur(new UUID(3, 1));
    private static final MotifDeChangement ABSENCE = MotifDeChangement.de(new IdentifiantValeur(new UUID(4, 1)),
            "Congé de maladie");
    private static final Geste GESTE = new Geste("pilote", MAINTENANT);
    private static final UUID SUSPENSION = new UUID(5, 5);

    private OccurrenceDIntervention occurrence;
    private SuspensionDesServices suspension;
    private PerimetreDuTransfert perimetre;
    private TransfertDeCharge transfert;
    private RuntimeException refus;

    private static OccurrenceDIntervention occurrence(LocalDate jour, IdentifiantUsager usager, String intervenant) {
        Instant debut = jour.atTime(14, 0).toInstant(ZoneOffset.UTC);
        return new OccurrenceDIntervention(UUID.randomUUID(), new UUID(9, 9), ICI, new IdentifiantEquipe(new UUID(1, 1)),
                Optional.of(usager), jour, new Intervalle(debut, debut.plusSeconds(2700)), false, null,
                List.of(new Participant(intervenant, "pilote", MAINTENANT, null, List.of())));
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException leRefus) {
            refus = leRefus;
        }
    }

    @Etantdonné("une occurrence du {string} assignée à {string}")
    public void uneOccurrence(String jour, String intervenant) {
        occurrence = occurrence(LocalDate.parse(jour), USAGER, intervenant);
    }

    @Etantdonné("l'occurrence est suspendue")
    public void suspendue() {
        occurrence = occurrence.suspendre(SUSPENSION);
    }

    @Quand("{string} y est remplacée par {string} pour absence")
    public void remplacer(String sortant, String entrant) {
        tenter(() -> occurrence = occurrence.remplacer(new Retrait(sortant, entrant, ABSENCE, "pilote", MAINTENANT,
                Optional.empty()), new Participant(entrant, "pilote", MAINTENANT, null, List.of())));
    }

    @Quand("{string} est réassignée à l'occurrence")
    public void reassigner(String intervenant) {
        tenter(() -> occurrence.accueillir(List.of(new Participant(intervenant, "pilote", MAINTENANT, null,
                List.of()))));
    }

    @Alors("l'occurrence compte pour seul participant {string}")
    public void seulParticipant(String intervenant) {
        assertThat(occurrence.intervenants()).containsExactly(intervenant);
    }

    @Alors("le retrait de {string} garde son motif")
    public void retraitMotive(String intervenant) {
        assertThat(occurrence.retraits()).singleElement().satisfies(retrait -> {
            assertThat(retrait.intervenant()).isEqualTo(intervenant);
            assertThat(retrait.motif()).isEqualTo(ABSENCE);
        });
    }

    @Alors("le geste de continuité est refusé avec {string}")
    public void refuse(String extrait) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).contains(extrait);
    }

    @Etantdonné("une suspension des services de l'usager à compter du {string}")
    public void uneSuspension(String jour) {
        suspension = nouvelle(LocalDate.parse(jour));
    }

    private static SuspensionDesServices nouvelle(LocalDate du) {
        return SuspensionDesServices.nouvelle(SUSPENSION, ICI, USAGER, new SuspensionDesServices.Visee(ABSENCE,
                new SuspensionDesServices.Periode(du, Optional.empty()), Set.of(), GESTE), AUJOURD_HUI);
    }

    @Quand("une suspension des services commence le {string}")
    public void suspensionPassee(String jour) {
        tenter(() -> nouvelle(LocalDate.parse(jour)));
    }

    @Alors("l'occurrence de l'usager du {string} est visée")
    public void visee(String jour) {
        assertThat(suspension.vise(occurrence(LocalDate.parse(jour), USAGER, "inf.a"), SERVICE, MAINTENANT)).isTrue();
    }

    @Alors("l'occurrence d'un autre usager du {string} n'est pas visée")
    public void nonVisee(String jour) {
        assertThat(suspension.vise(occurrence(LocalDate.parse(jour), AUTRE, "inf.a"), SERVICE, MAINTENANT)).isFalse();
    }

    @Quand("les services reprennent le {string}")
    public void reprendre(String jour) {
        suspension = suspension.reprendre(new Reprise(LocalDate.parse(jour), Optional.empty(), GESTE), AUJOURD_HUI);
    }

    @Alors("l'occurrence suspendue du {string} est rendue")
    public void rendue(String jour) {
        assertThat(suspension.rend(occurrence(LocalDate.parse(jour), USAGER, "inf.a").suspendre(SUSPENSION)))
                .isTrue();
    }

    @Alors("l'occurrence suspendue du {string} n'est pas rendue")
    public void nonRendue(String jour) {
        assertThat(suspension.rend(occurrence(LocalDate.parse(jour), USAGER, "inf.a").suspendre(SUSPENSION)))
                .isFalse();
    }

    @Etantdonné("un transfert en bloc de {string} à {string} à compter du {string}")
    public void unTransfert(String sortant, String entrant, String jour) {
        perimetre = new PerimetreDuTransfert(sortant, entrant, Optional.empty(), LocalDate.parse(jour));
    }

    @Alors("l'occurrence de {string} du {string} est transférée")
    public void transferee(String intervenant, String jour) {
        assertThat(perimetre.vise(occurrence(LocalDate.parse(jour), USAGER, intervenant), MAINTENANT)).isTrue();
    }

    @Alors("l'occurrence de {string} du {string} n'est pas transférée")
    public void nonTransferee(String intervenant, String jour) {
        assertThat(perimetre.vise(occurrence(LocalDate.parse(jour), USAGER, intervenant), MAINTENANT)).isFalse();
    }

    private static ElementDeCharge tache(String libelle) {
        return new ElementDeCharge(NatureDeCharge.TACHE, UUID.randomUUID(), Optional.of(USAGER), libelle,
                Optional.empty());
    }

    @Quand("le transfert est inscrit avec une tâche laissée en place")
    public void inscritVide() {
        tenter(() -> new TransfertDeCharge(UUID.randomUUID(), ICI, perimetre, ABSENCE, Optional.empty(), GESTE,
                List.of(tache("Rappeler").empeche("Hors de l'équipe"))));
    }

    @Quand("le transfert est inscrit avec une tâche transférée et une tâche laissée en place")
    public void inscrit() {
        transfert = new TransfertDeCharge(UUID.randomUUID(), ICI, perimetre, ABSENCE, Optional.empty(), GESTE,
                List.of(tache("Rappeler"), tache("Visiter").empeche("Hors de l'équipe")));
    }

    @Alors("le rapport compte {int} élément transféré et {int} laissé en place")
    public void rapport(int transferes, int laisses) {
        assertThat(transfert.transferes()).isEqualTo(transferes);
        assertThat(transfert.laissesEnPlace()).isEqualTo(laisses);
    }
}
