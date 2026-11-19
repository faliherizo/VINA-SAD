package ca.vinaitsolution.telesoin.domain.bdd.demande;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle;
import ca.vinaitsolution.telesoin.domain.demande.CycleDeVieDesDemandes;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.NatureDeDemande;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Étapes de la fonctionnalité « Cycle de vie d'une demande de services » (US-401, CE-01 à CE-07).
 *
 * <p>Instants fixes plutôt que l'horloge du système : le domaine reçoit le temps, il ne le lit pas.
 */
public class EtapesDuCycleDeVieDUneDemande {

    private static final Instant RECUE = Instant.parse("2027-02-01T14:00:00Z");
    private static final Instant MAINTENANT = Instant.parse("2027-02-02T15:00:00Z");
    private static final DefinitionDeCycleDeVie CYCLE = DefinitionDeCycleDeVie.publier(
            CycleDeVieDesDemandes.DECLARATION, CycleDeVieDesDemandes.DECLARATION.parDefaut(),
            new DefinitionDeCycleDeVie.Publication(1, "plateforme", RECUE, permission -> true));

    private DemandeDeService demande;
    private RuntimeException refus;
    private long lignes;

    @Etantdonné("une demande de services reçue selon le cycle par défaut")
    public void uneDemandeRecue() {
        DemandeDeService.Reception reception = new DemandeDeService.Reception(UUID.randomUUID(),
                new IdentifiantUsager(UUID.randomUUID()), IdentifiantEtablissement.capitaleNationale(),
                new DemandeDeService.Rattachements(valeur(), Optional.empty(), Optional.empty(), valeur()),
                new DemandeDeService.Priorisation(valeur(), null), "Soins de plaie à domicile", null,
                new IdentifiantEquipe(UUID.randomUUID()), RECUE);
        demande = DemandeDeService.recevoir(reception, CYCLE, acte());
    }

    @Etantdonné("la demande a été prise en charge")
    public void priseEnCharge() {
        demande.transiter(CYCLE, "PRENDRE_EN_CHARGE", null, acte());
    }

    @Etantdonné("la demande a été fermée avec le motif {string}")
    public void fermee(String motif) {
        demande.transiter(CYCLE, "FERMER", motif, acte());
    }

    @Quand("l'intervenant emprunte la transition {string} sans motif")
    public void transiterSansMotif(String transition) {
        tenter(transition, null);
    }

    @Quand("l'intervenant emprunte la transition {string} avec le motif {string}")
    public void transiterAvecMotif(String transition, String motif) {
        tenter(transition, motif);
    }

    @Alors("la demande est à l'état {string} de nature {string}")
    public void etat(String etat, String nature) {
        assertThat(demande.position()).isEqualTo(new PositionDansLeCycle(etat, 1));
        assertThat(demande.nature()).isEqualTo(NatureDeDemande.valueOf(nature));
    }

    @Alors("son historique compte {int} événement(s)")
    public void historique(int nombre) {
        assertThat(demande.nouveauxEvenements()).hasSize(nombre);
    }

    @Alors("le geste est refusé avec un message contenant {string}")
    public void refuse(String extrait) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
    }

    /** Un geste refusé est retenu, non propagé : le scénario vérifie ensuite que rien n'a changé. */
    private void tenter(String transition, String motif) {
        try {
            demande.transiter(CYCLE, transition, motif, acte());
        } catch (RegleMetierViolee refuse) {
            refus = refuse;
        }
    }

    private DemandeDeService.Acte acte() {
        return new DemandeDeService.Acte(new UUID(9, ++lignes), "inf.gagnon", MAINTENANT);
    }

    private static IdentifiantValeur valeur() {
        return new IdentifiantValeur(UUID.randomUUID());
    }
}
