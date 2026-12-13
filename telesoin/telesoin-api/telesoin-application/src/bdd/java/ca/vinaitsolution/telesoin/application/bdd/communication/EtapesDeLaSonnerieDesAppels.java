package ca.vinaitsolution.telesoin.application.bdd.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.communication.EnregistrerUnAppareilDeSonnerie;
import ca.vinaitsolution.telesoin.application.communication.FaireSonnerLesAppareils;
import ca.vinaitsolution.telesoin.application.doubles.AppareilsDeSonnerieEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.AppareilsDeSonnerieEnMemoire.PasserelleEnregistreuse;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.IssueDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.SignalDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Quand;
import io.cucumber.java.fr.Etantdonné;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Étapes de la sonnerie des appels par notification poussée (US-634, ADR-0251). */
public class EtapesDeLaSonnerieDesAppels {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGERE = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private final Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private final AppareilsDeSonnerieEnMemoire appareils = new AppareilsDeSonnerieEnMemoire();
    private final DepotsEnMemoire.Consentements consentements = new DepotsEnMemoire.Consentements();
    private final Map<VoieDeSonnerie, PasserelleEnregistreuse> voies = Map.of(
            VoieDeSonnerie.APNS_VOIP, new PasserelleEnregistreuse(VoieDeSonnerie.APNS_VOIP, EtapesDeLaSonnerieDesAppels::repondre),
            VoieDeSonnerie.FCM, new PasserelleEnregistreuse(VoieDeSonnerie.FCM, EtapesDeLaSonnerieDesAppels::repondre));
    private final EnregistrerUnAppareilDeSonnerie inscription =
            new EnregistrerUnAppareilDeSonnerie(appareils, consentements, horloge);
    private final FaireSonnerLesAppareils sonnerie = new FaireSonnerLesAppareils(appareils, consentements,
            List.copyOf(voies.values()), horloge);
    private UUID appel;
    private FaireSonnerLesAppareils.Bilan bilan;
    private RuntimeException refus;

    /* Un téléphone désinstallé : la voie le dit périmé. */
    private static IssueDeSonnerie repondre(ca.vinaitsolution.telesoin.domain.communication.sonnerie.JetonDeSonnerie jeton) {
        return jeton.valeur().startsWith("desinstalle")
                ? new IssueDeSonnerie.JetonPerime("désinscrit") : new IssueDeSonnerie.Remise();
    }

    private static ContexteAutorisation contexte(String qui, Role role) {
        return new ContexteAutorisation(qui, ICI, Set.of(), EnumSet.of(role));
    }

    private static String jeton(String voie, String prefixe) {
        return "APNS_VOIP".equals(voie) ? "ab".repeat(32) : prefixe + ":" + "f".repeat(40);
    }

    private void ouvrir(String appelant, EtatAppel etat) {
        appel = appel == null || etat == EtatAppel.OUVERT ? UUID.randomUUID() : appel;
        bilan = sonnerie.annoncer(ICI, new FaireSonnerLesAppareils.AppelAnnonce(appel, USAGERE, etat, true, appelant,
                MAINTENANT));
    }

    @Etantdonné("l'usagère a inscrit son téléphone par la voie {string}")
    public void usagereInscrite(String voie) {
        inscription.enregistrer(contexte(USAGERE.toString(), Role.ROLE_TS_USAGER), USAGERE, jeton(voie, "usagere"), voie);
    }

    @Etantdonné("l'usagère a inscrit un téléphone désinstallé par la voie {string}")
    public void usagereDesinstallee(String voie) {
        inscription.enregistrer(contexte(USAGERE.toString(), Role.ROLE_TS_USAGER), USAGERE,
                jeton(voie, "desinstalle"), voie);
    }

    @Etantdonné("le proche {string} consenti a inscrit son téléphone par la voie {string}")
    public void procheInscrit(String proche, String voie) {
        consentements.enregistrer(Consentement.accorder(USAGERE, ICI, new Consentement.Beneficiaire(proche,
                new IdentifiantValeur(UUID.randomUUID()), PorteeConsentement.consultationSeule()),
                MAINTENANT.minusSeconds(3600), "inf.tremblay"));
        inscription.enregistrer(contexte(proche, Role.ROLE_TS_PROCHE), USAGERE, jeton(voie, "proche"), voie);
    }

    @Quand("l'infirmière ouvre un appel vidéo")
    public void infirmiereAppelle() {
        voies.values().forEach(voie -> voie.poussees.clear());
        ouvrir("inf.tremblay", EtatAppel.OUVERT);
    }

    @Quand("l'usagère ouvre elle-même un appel")
    public void usagereAppelle() {
        ouvrir(USAGERE.toString(), EtatAppel.OUVERT);
    }

    @Quand("l'appel passe à l'état {string}")
    public void etat(String etat) {
        voies.values().forEach(voie -> voie.poussees.clear());
        ouvrir("inf.tremblay", EtatAppel.valueOf(etat));
    }

    @Quand("le consentement de {string} est révoqué")
    public void revoquer(String proche) {
        Consentement consentement = consentements.dontBeneficie(proche).getFirst();
        consentement.revoquer("retrait par l'usagère", MAINTENANT.minusSeconds(1));
        consentements.enregistrer(consentement);
    }

    @Quand("l'infirmière tente d'inscrire son téléphone au dossier")
    public void infirmiereInscrit() {
        tenter(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT));
    }

    @Quand("le proche {string} tente d'inscrire son téléphone au dossier")
    public void procheSansTitre(String proche) {
        tenter(contexte(proche, Role.ROLE_TS_PROCHE));
    }

    private void tenter(ContexteAutorisation contexte) {
        try {
            inscription.enregistrer(contexte, USAGERE, jeton("FCM", "tentative"), "FCM");
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }

    @Alors("la voie {string} a reçu {int} poussée {string}")
    public void poussees(String voie, int nombre, String geste) {
        assertThat(voies.get(VoieDeSonnerie.valueOf(voie)).poussees)
                .filteredOn(poussee -> poussee.signal().geste() == SignalDeSonnerie.Geste.valueOf(geste))
                .hasSize(nombre);
    }

    @Alors("la voie {string} n'a reçu aucune poussée")
    public void aucunePoussee(String voie) {
        assertThat(voies.get(VoieDeSonnerie.valueOf(voie)).poussees).isEmpty();
    }

    @Alors("la dernière poussée ne porte que l'appel, le geste, la vidéo et l'échéance à {int} minutes")
    public void chargeUtile(int minutes) {
        SignalDeSonnerie signal = voies.get(VoieDeSonnerie.APNS_VOIP).poussees.getLast().signal();
        assertThat(signal.chargeUtile()).containsOnlyKeys("type", "appel", "geste", "video", "expireA")
                .containsEntry("appel", appel.toString()).containsEntry("video", "oui")
                .containsEntry("expireA", MAINTENANT.plusSeconds(60L * minutes).toString())
                .doesNotContainValue(USAGERE.toString());
    }

    @Alors("aucune poussée n'a été remise et {int} jeton périmé a été retiré")
    public void perime(int perimes) {
        assertThat(bilan).isEqualTo(new FaireSonnerLesAppareils.Bilan(0, perimes, 0));
    }

    @Et("le dossier n'a plus d'appareil de sonnerie")
    public void plusDAppareil() {
        assertThat(appareils.duDossier(ICI, USAGERE)).isEmpty();
    }

    @Alors("l'inscription est refusée")
    public void refusee() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
        assertThat(appareils.contenu).isEmpty();
    }
}
