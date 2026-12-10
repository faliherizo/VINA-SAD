package ca.vinaitsolution.telesoin.application.bdd.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.servicerendu.CommandeConstat;
import ca.vinaitsolution.telesoin.application.servicerendu.CommandePreuve;
import ca.vinaitsolution.telesoin.application.servicerendu.MondeDesPreuvesDeConfirmation;
import ca.vinaitsolution.telesoin.application.servicerendu.SignatureSurPlaceDeLUsager.PresenceDeLIntervenant;
import ca.vinaitsolution.telesoin.application.servicerendu.SignatureSurPlaceDeLUsager.VueSessionSurPlace;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueOccurrence;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueSignatureDeLUsager;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.servicerendu.DemandeDeSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Étapes de « Faire signer l'usager sur place dans une session intégrée du fournisseur » (US-606, ADR-0209). */
public class EtapesDeLaSignatureSurPlace {

    private static final PresenceDeLIntervenant PRESENTE = new PresenceDeLIntervenant(
            Instant.parse("2027-03-02T14:55:00Z"), Set.of("pwd", "otp"), "fr");

    private MondeDesPreuvesDeConfirmation monde;
    private VueOccurrence vue;
    private VueSessionSurPlace session;
    private RuntimeException refus;

    @Etantdonné("la visite d'hier chez Louise Tremblay, à faire signer sur place")
    public void visite() {
        monde = new MondeDesPreuvesDeConfirmation();
        monde.parametres.put(ModeDeConfirmation.SIGNATURE_DE_L_USAGER.parametre(), "true");
    }

    @Etantdonné("l'établissement a retenu la signature sur place")
    public void retenue() {
        monde.surPlace.offrir();
    }

    @Etantdonné("{string} a ouvert la session sur place pour {string} en qualité {string}")
    public void aOuvert(String qui, String signataire, String qualite) {
        ouvrir(qui, signataire, qualite);
        assertThat(refus).isNull();
    }

    @Etantdonné("la personne a signé dans la session")
    public void signee() {
        monde.surPlace.signer(session.enveloppe());
    }

    @Quand("{string} consulte la visite à signer sur place")
    public void consulter(String qui) {
        vue = monde.confirmer.consulter(monde.personne(qui), occurrence());
    }

    @Quand("{string} ouvre la session sur place pour {string} en qualité {string}")
    public void ouvrir(String qui, String signataire, String qualite) {
        tenter(() -> session = monde.signatureSurPlace.ouvrir(monde.personne(qui), occurrence(),
                commande(signataire, qualite, null), PRESENTE));
    }

    @Quand("{string} confirme pour {string} avec l'enveloppe")
    public void confirmer(String qui, String signataire) {
        tenter(() -> vue = monde.confirmer.confirmer(monde.personne(qui), occurrence(),
                commande(signataire, "USAGER", session.enveloppe())));
    }

    @Quand("{string} abandonne la session sur place")
    public void abandonner(String qui) {
        monde.signatureSurPlace.annuler(monde.personne(qui), occurrence(), session.enveloppe(),
                commande("Louise Tremblay", "USAGER", null));
    }

    @Alors("la signature sur place est offerte par {string}")
    public void offerte(String fournisseur) {
        assertThat(vue.signatureSurPlace().fournisseur()).isEqualTo(fournisseur);
        assertThat(vue.signatureSurPlace().origine()).startsWith("https://");
    }

    @Alors("la signature sur place n'est pas offerte")
    public void nonOfferte() {
        assertThat(vue.signatureSurPlace()).isNull();
    }

    @Alors("une enveloppe est ouverte chez le fournisseur")
    public void ouverte() {
        assertThat(refus).isNull();
        assertThat(session.enveloppe()).isNotBlank();
        assertThat(session.adresse()).startsWith(session.origine() + "/integre/");
    }

    @Alors("le fournisseur n'a reçu qu'une empreinte, le nom {string} et l'intervenante {string}")
    public void minimise(String nom, String intervenante) {
        DemandeDeSignatureSurPlace demande = monde.surPlace.demandes().getFirst();
        assertThat(demande.empreinte()).matches("[0-9a-f]{64}");
        assertThat(demande.signataire().nom()).isEqualTo(nom);
        assertThat(demande.signataire().represente()).isEmpty();
        assertThat(demande.accompagnant().compte()).isEqualTo(intervenante);
        assertThat(monde.empreintesTransmises).as("le sceau interne n'est pas sollicité").isEmpty();
    }

    @Alors("le fournisseur sait que la personne représentée est {string}")
    public void represente(String usager) {
        assertThat(monde.surPlace.demandes().getFirst().signataire().represente()).contains(usager);
    }

    @Alors("la visite signée sur place est confirmée")
    public void confirmee() {
        assertThat(refus).isNull();
        assertThat(vue.serviceRendu().versions().getFirst().mecanisme()).isEqualTo("SIGNATURE_DE_L_USAGER");
    }

    @Alors("la preuve nomme l'enveloppe, sans tracé, scellée par {string} sur l'empreinte du récapitulatif")
    public void preuve(String fournisseur) {
        VueSignatureDeLUsager signature = vue.serviceRendu().versions().getFirst().preuve().signature();
        assertThat(signature.enveloppe()).isEqualTo(session.enveloppe());
        assertThat(signature.trace()).isNull();
        assertThat(signature.fournisseur()).isEqualTo(fournisseur);
        assertThat(signature.horodate()).isTrue();
        assertThat(signature.integre()).isTrue();
        assertThat(signature.empreinte()).isEqualTo(SceauDeLaPreuve.empreinteDe(signature.recapitulatif()))
                .isEqualTo(monde.surPlace.demandes().getFirst().empreinte());
    }

    @Alors("la confirmation sur place est refusée")
    public void refusee() {
        assertThat(refus).isNotNull().isNotInstanceOf(AccesRefuse.class);
    }

    @Alors("la confirmation sur place est refusée parce qu'elle {string}")
    public void refuseeParce(String motif) {
        assertThat(refus).isNotNull().hasMessageContaining(motif);
    }

    @Alors("l'ouverture sur place est refusée parce qu'elle {string}")
    public void ouvertureRefusee(String motif) {
        assertThat(refus).isNotNull().hasMessageContaining(motif);
    }

    @Alors("la visite à signer sur place n'a pas de service rendu")
    public void sansServiceRendu() {
        assertThat(monde.confirmer.consulter(monde.personne("inf.a"), occurrence()).serviceRendu()).isNull();
    }

    @Alors("l'enveloppe est annulée chez le fournisseur")
    public void annulee() {
        assertThat(monde.surPlace.estAnnulee(session.enveloppe())).isTrue();
    }

    @Alors("l'accès à la signature sur place est refusé")
    public void accesRefuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("rien n'est envoyé au fournisseur")
    public void rienEnvoye() {
        assertThat(monde.surPlace.demandes()).isEmpty();
    }

    private String occurrence() {
        return monde.visite.identifiant().toString();
    }

    private CommandeConstat commande(String signataire, String qualite, String enveloppe) {
        return new CommandeConstat(ModeDeConfirmation.SIGNATURE_DE_L_USAGER, null,
                monde.valeur(ReferentielsDesServicesRendus.STATUT, "REALISE"), null,
                MondeDesPreuvesDeConfirmation.HIER.atTime(9, 5), MondeDesPreuvesDeConfirmation.HIER.atTime(9, 55), null,
                null, List.of(), null, null, new CommandePreuve(new CommandePreuve.SignatureRecueillie(signataire,
                qualite, null, enveloppe), null, null));
    }

    private void tenter(Runnable geste) {
        refus = null;
        try {
            geste.run();
        } catch (RuntimeException leve) {
            refus = leve;
        }
    }
}
