package ca.vinaitsolution.telesoin.domain.bdd.continuite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.Geste;
import ca.vinaitsolution.telesoin.domain.continuite.JoursDAbsence;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.PerimetreDuTransfert;
import ca.vinaitsolution.telesoin.domain.continuite.PropositionDeContinuite;
import ca.vinaitsolution.telesoin.domain.continuite.SeuilDeTransfertTemporaire;
import ca.vinaitsolution.telesoin.domain.continuite.TransfertDeCharge;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Étapes de « Seuil de durée par type d'absence » (US-584, CE-01 à CE-11), sur le domaine seul. Aujourd'hui : lundi
 * 23 novembre 2026; jours fixes, le domaine reçoit le temps.
 */
public class EtapesDuSeuilDeDureeParTypeDAbsence {

    private static final LocalDate AUJOURD_HUI = LocalDate.of(2026, 11, 23);
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final UUID PASSEE = new UUID(7, 1);

    private SeuilDeTransfertTemporaire seuil;
    private PropositionDeContinuite proposition;
    private PerimetreDuTransfert perimetre;
    private TransfertDeCharge transfert;
    private RuntimeException refus;

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException leRefus) {
            refus = leRefus;
        }
    }

    private static JoursDAbsence jours(String du, String au) {
        return new JoursDAbsence(LocalDate.parse(du), LocalDate.parse(au));
    }

    @Etantdonné("un type d'absence dont le seuil est de {int} jours")
    public void unSeuil(int jours) {
        seuil = new SeuilDeTransfertTemporaire(jours);
    }

    @Quand("la continuité propose pour une absence du {string} au {string}")
    public void proposer(String du, String au) {
        tenter(() -> proposition = PropositionDeContinuite.pour(jours(du, au), seuil, AUJOURD_HUI));
    }

    @Quand("le seuil d'un type est lu à {string}")
    public void seuilLu(String attribut) {
        tenter(() -> seuil = SeuilDeTransfertTemporaire.selon(Optional.of(attribut)));
    }

    @Quand("le seuil d'un type sans attribut est lu")
    public void seuilAbsent() {
        seuil = SeuilDeTransfertTemporaire.selon(Optional.empty());
    }

    @Etantdonné("un transfert temporaire de {string} à {string} du {string} au {string}")
    public void temporaire(String sortant, String entrant, String du, String au) {
        perimetre = new PerimetreDuTransfert(sortant, entrant, Optional.empty(), LocalDate.parse(du),
                Optional.of(LocalDate.parse(au)));
    }

    @Quand("un transfert temporaire de {string} à {string} va du {string} au {string}")
    public void temporaireIncoherent(String sortant, String entrant, String du, String au) {
        tenter(() -> temporaire(sortant, entrant, du, au));
    }

    @Etantdonné("un transfert sans terme de {string} à {string} à compter du {string}")
    public void sansTerme(String sortant, String entrant, String du) {
        perimetre = new PerimetreDuTransfert(sortant, entrant, Optional.empty(), LocalDate.parse(du));
    }

    @Quand("le transfert est exécuté avec une tâche passée, une tâche laissée en place et une visite passée")
    public void execute() {
        transfert = new TransfertDeCharge(new UUID(6, 1), ICI, perimetre,
                MotifDeChangement.de(new IdentifiantValeur(new UUID(4, 1)), null), Optional.empty(),
                new Geste("pilote", MAINTENANT), List.of(
                new ElementDeCharge(NatureDeCharge.TACHE, PASSEE, Optional.empty(), "Pansement", Optional.empty()),
                new ElementDeCharge(NatureDeCharge.TACHE, new UUID(7, 2), Optional.empty(), "Appel",
                        Optional.of("Hors de vos équipes")),
                new ElementDeCharge(NatureDeCharge.OCCURRENCE, new UUID(7, 3), Optional.empty(), "Visite",
                        Optional.empty())));
    }

    @Quand("le transfert est rendu")
    public void rendu() {
        tenter(transfert::aRendre);
    }

    @Alors("la voie proposée est {string}")
    public void voie(String voie) {
        assertThat(proposition.voie().name()).isEqualTo(voie);
    }

    @Alors("les jours à l'occurrence vont du {string} au {string}")
    public void aLOccurrence(String du, String au) {
        assertThat(proposition.aLOccurrence()).contains(jours(du, au));
    }

    @Alors("aucun transfert n'est proposé")
    public void aucunTransfert() {
        assertThat(proposition.enTransfert()).isEmpty();
    }

    @Alors("le transfert proposé va du {string} au {string}")
    public void enTransfert(String du, String au) {
        assertThat(proposition.enTransfert()).contains(jours(du, au));
    }

    @Alors("aucun jour n'est à l'occurrence")
    public void rienALOccurrence() {
        assertThat(proposition.aLOccurrence()).isEmpty();
    }

    @Alors("la proposition est refusée avec {string}")
    public void refusee(String texte) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).contains(texte);
    }

    @Alors("le seuil lu est de {int} jours")
    public void seuilDe(int jours) {
        assertThat(seuil.jours()).isEqualTo(jours);
    }

    private static OccurrenceDIntervention occurrence(String intervenant, LocalDate jour) {
        Instant debut = jour.atTime(14, 0).toInstant(ZoneOffset.UTC);
        return new OccurrenceDIntervention(UUID.randomUUID(), new UUID(9, 9), ICI, new IdentifiantEquipe(new UUID(1, 1)),
                Optional.of(new IdentifiantUsager(new UUID(2, 2))), jour, new Intervalle(debut, debut.plusSeconds(2700)),
                false, null, List.of(new Participant(intervenant, "pilote", MAINTENANT, null, List.of())));
    }

    @Alors("l'occurrence de {string} du {string} est visée par le transfert")
    public void visee(String intervenant, String jour) {
        assertThat(perimetre.vise(occurrence(intervenant, LocalDate.parse(jour)), MAINTENANT)).isTrue();
    }

    @Alors("l'occurrence de {string} du {string} n'est pas visée par le transfert")
    public void nonVisee(String intervenant, String jour) {
        assertThat(perimetre.vise(occurrence(intervenant, LocalDate.parse(jour)), MAINTENANT)).isFalse();
    }

    @Alors("seule la tâche passée est à rendre")
    public void seulePassee() {
        assertThat(transfert.aRendre()).containsExactly(PASSEE);
    }

    @Alors("le retour va de {string} à {string}, sans terme")
    public void retour(String sortant, String entrant) {
        PerimetreDuTransfert retour = perimetre.retour(AUJOURD_HUI.plusDays(6));
        assertThat(retour.sortant()).isEqualTo(sortant);
        assertThat(retour.entrant()).isEqualTo(entrant);
        assertThat(retour.estTemporaire()).isFalse();
    }
}
