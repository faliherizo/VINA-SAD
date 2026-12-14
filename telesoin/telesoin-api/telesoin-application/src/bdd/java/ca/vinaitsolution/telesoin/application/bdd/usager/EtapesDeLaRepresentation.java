package ca.vinaitsolution.telesoin.application.bdd.usager;

import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai.personnel;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.PortailDeLUsagerDEssai;
import ca.vinaitsolution.telesoin.application.usager.ActiverLeCompteDuPortail;
import ca.vinaitsolution.telesoin.application.usager.AvisALEquipe;
import ca.vinaitsolution.telesoin.application.usager.CommandeDeRemise;
import ca.vinaitsolution.telesoin.application.usager.ConsignerLInaptitude;
import ca.vinaitsolution.telesoin.application.usager.DesignerUnRepresentant;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.consentement.SeuilDAge;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLaRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.MotifDeFinDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.PolitiqueDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.Representation;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Étapes de « Représentation, inaptitude et mineur » (US-646, CE-01 à CE-09). */
public class EtapesDeLaRepresentation {

    private static final String COMPTE_DE_RITA = "u7kq-3mpx-9w";
    private static final String MOT_DE_PASSE = "un mot de passe assez long";

    private final PortailDeLUsagerDEssai banc = new PortailDeLUsagerDEssai();
    private final ContexteAutorisation infirmiere = personnel(Role.ROLE_TS_INTERVENANT);
    private IdentifiantUsager rita;
    private IdentifiantUsager leo;
    private DesignerUnRepresentant.InvitationDuRepresentant invitee;
    private ActiverLeCompteDuPortail.CompteActive active;
    private InviterAuPortail.InvitationRemise invitationDeLeo;
    private RuntimeException refus;

    private void tenter(Runnable geste) {
        refus = null;
        try {
            geste.run();
        } catch (RuntimeException exception) {
            refus = exception;
        }
    }

    private LocalDate aujourdhui() {
        return LocalDate.ofInstant(banc.maintenant.get(), ZoneOffset.UTC);
    }

    private DesignerUnRepresentant.CommandeTitre titre(String qualite, boolean avecPiece) {
        return new DesignerUnRepresentant.CommandeTitre(banc.qualite(qualite),
                avecPiece ? "Jugement" : null, avecPiece ? "500-14-000123" : null, null);
    }

    private void designer(IdentifiantUsager usager, String compte, String qualite, boolean avecPiece) {
        banc.designer.designer(infirmiere, usager, new DesignerUnRepresentant.CommandeDesignation(compte,
                titre(qualite, avecPiece)));
    }

    private Representation laSeule(IdentifiantUsager usager) {
        List<Representation> deLaFiche = banc.representations.deLaFiche(infirmiere, usager);
        assertThat(deLaFiche).hasSize(1);
        return deLaFiche.get(0);
    }

    private boolean marcSaisit(IdentifiantUsager usager) {
        ContexteAutorisation marc = new ContexteAutorisation("marc.boucher", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_PROCHE));
        return AccesAuDossier.admet(marc, usager, AccesAuDossier.Action.SAISIR_UNE_MESURE,
                banc.consentements.deLUsager(infirmiere, usager), banc.maintenant.get());
    }

    @Etantdonné("Rita, majeure, à la fiche")
    public void rita() {
        rita = banc.rita;
        banc.declarerLePortail(rita, Nature.ACCORD);
    }

    @Etantdonné("le compte de Rita au portail")
    public void compteDeRita() {
        banc.ouvrirLeCompteDeLUsager(rita);
    }

    @Etantdonné("l'inaptitude de Rita consignée")
    public void inaptitudeConsignee() {
        consignerLInaptitude();
    }

    @Etantdonné("Léo, qui a {int} ans")
    public void leoA(int ans) {
        leo = banc.inscrireNeLe(aujourdhui().minusYears(ans), "Boucher", "Léo");
        banc.declarerLePortail(leo, Nature.ACCORD);
    }

    @Etantdonné("Léo, qui aura {int} ans dans {int} jours")
    public void leoAura(int ans, int jours) {
        leo = banc.inscrireNeLe(aujourdhui().minusYears(ans).plusDays(jours), "Boucher", "Léo");
    }

    @Etantdonné("le seuil d'âge de l'établissement fixé à {int} ans")
    public void seuil(int ans) {
        banc.politique.set(new PolitiqueDeRepresentation(new SeuilDAge(ans), 12, 30, true, true));
    }

    @Etantdonné("{string} désigné comme {string} de Léo")
    public void designeDeLeo(String compte, String qualite) {
        designer(leo, compte, qualite, true);
    }

    @Etantdonné("{string} désigné comme {string} de Rita")
    public void designeDeRita(String compte, String qualite) {
        designer(rita, compte, qualite, true);
    }

    @Quand("l'infirmière désigne {string} comme {string}, jugement à l'appui")
    public void designeAvecPiece(String compte, String qualite) {
        designer(rita, compte, qualite, true);
    }

    @Quand("l'infirmière désigne {string} comme {string}, sans pièce")
    public void designeSansPiece(String compte, String qualite) {
        tenter(() -> designer(rita, compte, qualite, false));
    }

    @Quand("l'infirmière désigne {string} comme {string} de Léo")
    public void designeLeParent(String compte, String qualite) {
        designer(leo, compte, qualite, true);
    }

    @Quand("l'infirmière invite {string} comme {string}, jugement à l'appui")
    public void inviteUnRepresentant(String nom, String qualite) {
        invitee = banc.designer.inviter(infirmiere, rita, new DesignerUnRepresentant.CommandeInvitation(nom,
                titre(qualite, true), CommandeDeRemise.EN_PERSONNE));
    }

    @Quand("Paul active son invitation")
    public void paulActive() {
        active = banc.activer.activer(new ActiverLeCompteDuPortail.Demande(invitee.invitation().lienDActivation()
                .substring(InviterAuPortail.ADRESSE_D_ACTIVATION.length()), invitee.invitation().codeDeRemise(),
                LocalDate.of(1948, 5, 31), MOT_DE_PASSE));
    }

    @Quand("l'infirmière consigne l'inaptitude de Rita")
    public void consignerLInaptitude() {
        banc.inaptitude.consigner(infirmiere, rita, new ConsignerLInaptitude.CommandeInaptitude(aujourdhui(),
                "Tutelle au majeur, jugement du 2026-11-02"));
    }

    @Quand("l'infirmière lève l'inaptitude de Rita")
    public void leverLInaptitude() {
        banc.inaptitude.lever(infirmiere, rita);
    }

    @Quand("l'infirmière tente d'inviter Rita au portail")
    public void inviterRita() {
        tenter(() -> banc.inviter.inviterLUsager(infirmiere, rita, CommandeDeRemise.EN_PERSONNE));
    }

    @Quand("l'infirmière invite Léo au portail")
    public void inviterLeo() {
        tenter(() -> invitationDeLeo = banc.inviter.inviterLUsager(infirmiere, leo, CommandeDeRemise.EN_PERSONNE));
    }

    @Quand("{int} jours passent et le traitement des représentations passe")
    public void traitement(int jours) {
        banc.avancer(Duration.ofDays(jours));
        banc.traiterLesRepresentations.traiter(ICI);
    }

    @Alors("{string} représente Rita, revue dans {int} mois")
    public void represente(String compte, int mois) {
        Representation representation = laSeule(rita);
        assertThat(representation.lien().compte()).contains(compte);
        assertThat(representation.echeanceDeRevue()).isEqualTo(aujourdhui().plusMonths(mois));
        assertThat(banc.consentements.parIdentifiant(infirmiere, representation.lien().consentement().orElseThrow())
                .orElseThrow().portee().representation()).isTrue();
    }

    @Alors("Marc peut saisir une mesure au dossier de Rita")
    public void marcSaisitPourRita() {
        assertThat(marcSaisit(rita)).isTrue();
    }

    @Alors("Marc peut saisir une mesure au dossier de Léo")
    public void marcSaisitPourLeo() {
        assertThat(marcSaisit(leo)).isTrue();
    }

    @Alors("Marc ne peut plus saisir de mesure au dossier de Rita")
    public void marcNeSaisitPlus() {
        assertThat(marcSaisit(rita)).isFalse();
    }

    @Alors("le refus de la représentation est {string}")
    public void refus(String type) {
        assertThat(refus).isNotNull();
        assertThat(refus.getClass().getSimpleName()).isEqualTo(type);
    }

    @Alors("Rita n'a aucun représentant")
    public void aucunRepresentant() {
        assertThat(banc.representations.deLaFiche(infirmiere, rita)).isEmpty();
        assertThat(banc.consentements.deLUsager(infirmiere, rita)).isEmpty();
    }

    @Alors("la représentation de Rita attend l'activation")
    public void attend() {
        assertThat(laSeule(rita).etatLe(aujourdhui(), 30)).isEqualTo(EtatDeLaRepresentation.EN_ATTENTE_DE_L_ACTIVATION);
    }

    @Alors("la représentation de Rita est en vigueur, liée au compte ouvert")
    public void liee() {
        Representation representation = laSeule(rita);
        assertThat(representation.etatLe(aujourdhui(), 30)).isEqualTo(EtatDeLaRepresentation.EN_VIGUEUR);
        assertThat(representation.lien().compte()).contains(active.identifiant());
    }

    @Alors("le compte de Rita est suspendu pour inaptitude")
    public void suspendu() {
        assertThat(banc.comptes.parIdentifiantDeConnexion(COMPTE_DE_RITA).orElseThrow().estActif()).isFalse();
        assertThat(banc.suspensions.enVigueurDuCompte(infirmiere, COMPTE_DE_RITA))
                .extracting(suspension -> suspension.motif()).containsExactly(MotifDeSuspension.INAPTITUDE);
    }

    @Alors("le compte de Rita est de nouveau actif")
    public void actif() {
        assertThat(banc.comptes.parIdentifiantDeConnexion(COMPTE_DE_RITA).orElseThrow().estActif()).isTrue();
    }

    @Alors("l'invitation de Léo est émise")
    public void leoInvite() {
        assertThat(refus).isNull();
        assertThat(invitationDeLeo.codeDeRemise()).isNotBlank();
    }

    @Alors("l'équipe est avisée {string}")
    public void avisee(String nature) {
        assertThat(banc.avis).extracting(AvisALEquipe.Avis::nature).contains(AvisALEquipe.Nature.valueOf(nature));
    }

    @Alors("la représentation de Rita a pris fin pour {string}")
    public void finie(String motif) {
        assertThat(laSeule(rita).fin().orElseThrow().motif()).isEqualTo(MotifDeFinDeRepresentation.valueOf(motif));
    }
}
