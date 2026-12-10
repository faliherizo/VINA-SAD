package ca.vinaitsolution.telesoin.application.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.servicerendu.CommandePreuve.SignatureRecueillie;
import ca.vinaitsolution.telesoin.application.servicerendu.SignatureSurPlaceDeLUsager.PresenceDeLIntervenant;
import ca.vinaitsolution.telesoin.application.servicerendu.SignatureSurPlaceDeLUsager.VueSessionSurPlace;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueOccurrence;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueSignatureDeLUsager;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.servicerendu.DemandeDeSignatureSurPlace;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.QualiteDuSignataire;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * ADR-0209 — critère 7.6 du Devis : l'intervenante fait signer l'usager, ou son représentant légal, sur place, dans
 * une session du fournisseur de signature. L'ouverture passe les contrôles de la confirmation et n'envoie que
 * l'empreinte du récapitulatif; la confirmation relit l'enveloppe signée et conserve son sceau avec la preuve.
 */
@DisplayName("Signature de l'usager sur place par le fournisseur (critère 7.6, ADR-0209)")
class SignatureSurPlaceApplicationTest {

    private static final PresenceDeLIntervenant PRESENTE = new PresenceDeLIntervenant(
            Instant.parse("2027-03-02T14:55:00Z"), Set.of("pwd", "otp"), "fr");

    private MondeDesPreuvesDeConfirmation monde;

    @BeforeEach
    void preparer() {
        monde = new MondeDesPreuvesDeConfirmation();
        monde.parametres.put(ModeDeConfirmation.SIGNATURE_DE_L_USAGER.parametre(), "true");
        monde.surPlace.offrir();
    }

    private String occurrence() {
        return monde.visite.identifiant().toString();
    }

    private CommandeConstat commande(String signataire, String qualite, String trace, String enveloppe) {
        return new CommandeConstat(ModeDeConfirmation.SIGNATURE_DE_L_USAGER, null,
                monde.valeur(ReferentielsDesServicesRendus.STATUT, "REALISE"), null,
                MondeDesPreuvesDeConfirmation.HIER.atTime(9, 5), MondeDesPreuvesDeConfirmation.HIER.atTime(9, 55), null,
                null, List.of(), null, null, new CommandePreuve(new SignatureRecueillie(signataire, qualite, trace,
                enveloppe), null, null));
    }

    private VueSessionSurPlace ouvrir(String signataire, String qualite) {
        return monde.signatureSurPlace.ouvrir(monde.personne("inf.a"), occurrence(),
                commande(signataire, qualite, null, null), PRESENTE);
    }

    @Test
    @DisplayName("l'occurrence offre la signature sur place quand l'établissement l'a retenue et que l'usager peut signer")
    void offerte() {
        VueOccurrence vue = monde.confirmer.consulter(monde.personne("inf.a"), occurrence());

        assertThat(vue.signatureSurPlace().fournisseur()).isEqualTo("vinasign");
        assertThat(vue.signatureSurPlace().origine()).isEqualTo("https://signer.vinasign.essai");
        assertThat(monde.confirmer.consulter(monde.personne("pilote"), occurrence()).signatureSurPlace()).isNull();
    }

    @Test
    @DisplayName("l'ouverture n'envoie que l'empreinte du récapitulatif, le signataire déclaré et l'intervenante attestée")
    void ouverture() {
        VueSessionSurPlace session = ouvrir("Louise Tremblay", "USAGER");

        assertThat(session.enveloppe()).isEqualTo("enveloppe-1");
        assertThat(session.adresse()).startsWith("https://signer.vinasign.essai/integre/");
        assertThat(session.origine()).isEqualTo("https://signer.vinasign.essai");
        assertThat(session.expireLe()).isAfter(MondeDesPreuvesDeConfirmation.MAINTENANT);
        DemandeDeSignatureSurPlace demande = monde.surPlace.demandes().getFirst();
        assertThat(demande.empreinte()).matches("[0-9a-f]{64}");
        assertThat(demande.signataire().nom()).isEqualTo("Louise Tremblay");
        assertThat(demande.signataire().represente()).isEmpty();
        assertThat(demande.accompagnant().compte()).isEqualTo("inf.a");
        assertThat(demande.accompagnant().methodes()).containsExactlyInAnyOrder("pwd", "otp");
        assertThat(demande.langue()).isEqualTo("fr");
        assertThat(monde.empreintesTransmises).isEmpty();
    }

    @Test
    @DisplayName("le représentant légal signe au nom de l'usager de l'occurrence")
    void representant() {
        ouvrir("Marc Tremblay", "REPRESENTANT");

        DemandeDeSignatureSurPlace demande = monde.surPlace.demandes().getFirst();
        assertThat(demande.signataire().qualite()).isEqualTo(QualiteDuSignataire.REPRESENTANT);
        assertThat(demande.signataire().represente()).contains("Tremblay, Louise");
    }

    @Test
    @DisplayName("signée dans la session, la confirmation conserve le récapitulatif, l'enveloppe et le sceau du fournisseur")
    void confirmee() {
        VueSessionSurPlace session = ouvrir("Louise Tremblay", "USAGER");
        monde.surPlace.signer(session.enveloppe());

        VueSignatureDeLUsager signature = monde.confirmer.confirmer(monde.personne("inf.a"), occurrence(),
                        commande("Louise Tremblay", "USAGER", null, session.enveloppe())).serviceRendu().versions()
                .getFirst().preuve().signature();

        assertThat(signature.enveloppe()).isEqualTo("enveloppe-1");
        assertThat(signature.trace()).isNull();
        assertThat(signature.fournisseur()).isEqualTo("vinasign");
        assertThat(signature.horodate()).isTrue();
        assertThat(signature.integre()).isTrue();
        assertThat(signature.recapitulatif()).contains("Signataire : Louise Tremblay (l'usager)")
                .endsWith("dans une session de vinasign");
        assertThat(signature.empreinte()).isEqualTo(monde.surPlace.demandes().getFirst().empreinte())
                .isEqualTo(SceauDeLaPreuve.empreinteDe(signature.recapitulatif()));
    }

    @Test
    @DisplayName("refusée : une enveloppe pas encore signée, ou une confirmation qui n'est plus celle qu'on a fait signer")
    void nonSignee() {
        VueSessionSurPlace session = ouvrir("Louise Tremblay", "USAGER");

        assertThatThrownBy(() -> monde.confirmer.confirmer(monde.personne("inf.a"), occurrence(),
                commande("Louise Tremblay", "USAGER", null, session.enveloppe()))).hasMessageContaining("faite");
        monde.surPlace.signer(session.enveloppe());
        assertThatThrownBy(() -> monde.confirmer.confirmer(monde.personne("inf.a"), occurrence(),
                commande("Louis Tremblay", "USAGER", null, session.enveloppe()))).hasMessageContaining("relie pas");
    }

    @Test
    @DisplayName("l'annulation abandonne l'enveloppe de la même confirmation, jamais une autre")
    void annulee() {
        VueSessionSurPlace session = ouvrir("Louise Tremblay", "USAGER");

        assertThatThrownBy(() -> monde.signatureSurPlace.annuler(monde.personne("inf.a"), occurrence(),
                session.enveloppe(), commande("Autre", "USAGER", null, null))).hasMessageContaining("relie pas");
        monde.signatureSurPlace.annuler(monde.personne("inf.a"), occurrence(), session.enveloppe(),
                commande("Louise Tremblay", "USAGER", null, null));

        assertThat(monde.surPlace.estAnnulee(session.enveloppe())).isTrue();
    }

    @Test
    @DisplayName("refusée : un autre mécanisme, sans signataire, une qualité inconnue, ou un établissement qui ne l'offre pas")
    void refusee() {
        CommandeConstat parLIntervenant = new CommandeConstat(ModeDeConfirmation.PAR_L_INTERVENANT, null,
                monde.valeur(ReferentielsDesServicesRendus.STATUT, "REALISE"), null, null, null, null, null, List.of(),
                null, null);

        assertThatThrownBy(() -> monde.signatureSurPlace.ouvrir(monde.personne("inf.a"), occurrence(),
                parLIntervenant, PRESENTE)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("signature de l'usager");
        assertThatThrownBy(() -> monde.signatureSurPlace.ouvrir(monde.personne("inf.a"), occurrence(), null,
                PRESENTE)).hasMessageContaining("signature de l'usager");
        assertThatThrownBy(() -> ouvrir("Louise", "VOISINE")).hasMessageContaining("qui signe");
        assertThatThrownBy(() -> monde.signatureSurPlace.ouvrir(monde.personne("inf.a"), occurrence(),
                new CommandeConstat(ModeDeConfirmation.SIGNATURE_DE_L_USAGER, null,
                        monde.valeur(ReferentielsDesServicesRendus.STATUT, "REALISE"), null,
                        MondeDesPreuvesDeConfirmation.HIER.atTime(9, 5), MondeDesPreuvesDeConfirmation.HIER.atTime(9, 55), null, null,
                        List.of(), null, null), PRESENTE)).hasMessageContaining("Faites signer");
        MondeDesPreuvesDeConfirmation sansOffre = new MondeDesPreuvesDeConfirmation();
        sansOffre.parametres.put(ModeDeConfirmation.SIGNATURE_DE_L_USAGER.parametre(), "true");
        monde = sansOffre;
        assertThatThrownBy(() -> ouvrir("Louise", "USAGER")).hasMessageContaining("n'est pas offerte");
        assertThatThrownBy(() -> monde.confirmer.confirmer(monde.personne("inf.a"), occurrence(),
                commande("Louise", "USAGER", null, "enveloppe-1"))).hasMessageContaining("n'est pas offerte");
        assertThat(monde.confirmer.consulter(monde.personne("inf.a"), occurrence()).signatureSurPlace()).isNull();
    }

    @Test
    @DisplayName("seule l'intervenante assignée qui peut recueillir la signature ouvre la session")
    void autorisation() {
        assertThatThrownBy(() -> monde.signatureSurPlace.ouvrir(monde.personne("pilote"), occurrence(),
                commande("Louise", "USAGER", null, null), PRESENTE)).isInstanceOf(AccesRefuse.class);
        monde.retirer("inf.a", AccesAuxServicesRendus.RECUEILLIR_LA_SIGNATURE);
        assertThatThrownBy(() -> ouvrir("Louise", "USAGER")).isInstanceOf(AccesRefuse.class);
        assertThat(monde.surPlace.demandes()).isEmpty();
    }

    @Test
    @DisplayName("la présence de l'intervenante sans méthodes ni langue : aucune méthode, en français")
    void presence() {
        PresenceDeLIntervenant presence = new PresenceDeLIntervenant(Instant.EPOCH, null, null);

        assertThat(presence.methodes()).isEmpty();
        assertThat(presence.langue()).isEqualTo("fr");
        assertThatThrownBy(() -> new PresenceDeLIntervenant(null, Set.of(), "fr"))
                .isInstanceOf(NullPointerException.class);
        assertThat(new SignatureRecueillie("Louise", "USAGER", null).enveloppe()).isNull();
    }
}
