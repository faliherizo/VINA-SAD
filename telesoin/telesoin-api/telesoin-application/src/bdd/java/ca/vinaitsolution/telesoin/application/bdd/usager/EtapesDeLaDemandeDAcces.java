package ca.vinaitsolution.telesoin.application.bdd.usager;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DemandesDAccesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.application.usager.ActiverLeCompteDuPortail;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLaDemandeDAcces;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.PartDeLInvitation;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Étapes de « Demande d'accès au portail par l'usager » (US-650, CE-01 à CE-09). */
public class EtapesDeLaDemandeDAcces {

    private final DemandesDAccesDEssai banc = new DemandesDAccesDEssai();
    private final PortailDeLUsagerDEssai portail = banc.portail;
    private final ContexteAutorisation intervenante = personnel(Role.ROLE_TS_INTERVENANT);
    private final Map<String, IdentifiantUsager> fiches = new HashMap<>();
    private UUID demande;
    private ActiverLeCompteDuPortail.CompteActive compte;
    private RuntimeException refus;

    private void tenter(Runnable geste) {
        refus = null;
        try {
            geste.run();
        } catch (RuntimeException exception) {
            refus = exception;
        }
    }

    @Etantdonné("une fiche {string} {string} qui porte le courriel {string}")
    public void fiche(String prenom, String nom, String courriel) {
        fiches.put(prenom, banc.inscrire(ICI, prenom, nom, courriel));
    }

    @Quand("{string} {string} demande l'accès avec le courriel {string}")
    public void demander(String prenom, String nom, String courriel) {
        demande = banc.deposer(ICI, DemandesDAccesDEssai.saisie(prenom, nom, courriel, LangueDeLInvitation.FRANCAIS));
    }

    @Quand("l'examen des demandes passe")
    public void examiner() {
        banc.traiter.traiter(ICI);
    }

    @Quand("l'usager active le lien reçu sans code, avec sa date de naissance")
    public void activer() {
        String lien = portail.courriels.remis.getFirst().valeur();
        String jeton = lien.substring(lien.indexOf("jeton=") + "jeton=".length(), lien.indexOf('&'));
        compte = portail.activer.activer(new ActiverLeCompteDuPortail.Demande(jeton, null,
                DemandesDAccesDEssai.NAISSANCE, "Un mot de passe assez long 650"));
    }

    @Quand("l'intervenante accepte la demande pour la fiche de {string}")
    public void accepter(String prenom) {
        banc.gerer.accepter(intervenante, fiches.get(prenom), demande);
    }

    @Quand("l'intervenante rejette la demande avec le motif {string}")
    public void rejeter(String motif) {
        tenter(() -> banc.gerer.rejeter(intervenante, demande, motif));
    }

    @Quand("une personne du pilotage consulte la file")
    public void consulterSansPermission() {
        tenter(() -> banc.gerer.consulter(personnel(Role.ROLE_TS_PILOTAGE), new Pagination(0, 25)));
    }

    @Quand("{int} jours passent")
    public void jours(int jours) {
        portail.maintenant.set(portail.maintenant.get().plus(Duration.ofDays(jours)));
    }

    @Alors("l'accord « portail » de {string} est consigné par le système")
    public void accordConsigne(String prenom) {
        assertThat(portail.declarations.deLUsager(ICI, fiches.get(prenom))).singleElement().satisfies(accord -> {
            assertThat(accord.nature()).isEqualTo(DeclarationDeConsentement.Nature.ACCORD);
            assertThat(accord.preuve().recueilliPar()).isEqualTo("systeme");
        });
    }

    @Alors("un seul courriel part, à {string}, et ne porte que le lien de la demande")
    public void lienDeLaDemande(String adresse) {
        assertThat(portail.courriels.remis).singleElement().satisfies((MessageDInvitation message) -> {
            assertThat(message.destinataire()).isEqualTo(adresse);
            assertThat(message.part()).isEqualTo(PartDeLInvitation.LIEN_SANS_CODE);
            assertThat(message.valeur()).startsWith(PortailDeLUsagerDEssai.ORIGINE + "/activation#jeton=")
                    .endsWith("&demande=1");
        });
        assertThat(portail.textos.remis).isEmpty();
    }

    @Alors("aucun courriel ne part")
    public void aucunCourriel() {
        assertThat(portail.courriels.remis).isEmpty();
        assertThat(portail.invitations.contenu).isEmpty();
    }

    @Alors("la demande est {string}")
    public void etat(String etat) {
        assertThat(banc.lue(demande).suivi().etat()).isEqualTo(EtatDeLaDemandeDAcces.valueOf(etat));
    }

    @Alors("le compte est ouvert avec le second facteur imposé")
    public void secondFacteurImpose() {
        assertThat(compte.secondFacteurImpose()).isTrue();
    }

    @Alors("la file de l'intervenante est vide")
    public void fileVide() {
        assertThat(banc.gerer.consulter(intervenante, new Pagination(0, 25)).total()).isZero();
    }

    @Alors("le geste est refusé : {string}")
    public void refuse(String extrait) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).containsIgnoringCase(extrait);
    }

    @Alors("la demande est épurée")
    public void epuree() {
        assertThat(banc.demandes.contenu).noneMatch(lue -> lue.identifiant().equals(demande));
    }
}
