package ca.vinaitsolution.telesoin.application.bdd.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.servicerendu.CommandeConstat;
import ca.vinaitsolution.telesoin.application.servicerendu.CommandePreuve;
import ca.vinaitsolution.telesoin.application.servicerendu.CorrigerLesServicesRendus.CommandeCorrection;
import ca.vinaitsolution.telesoin.application.servicerendu.MondeDesPreuvesDeConfirmation;
import ca.vinaitsolution.telesoin.application.servicerendu.ReglesDesServicesRendusDeLEtablissement;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueOccurrence;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VuePreuve;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueVersion;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;

/** Étapes de « Confirmer un service par signature de l'usager, géolocalisation ou appel » (US-455, ADR-0103). */
public class EtapesDesPreuvesDeConfirmation {

    private MondeDesPreuvesDeConfirmation monde;
    private VueOccurrence vue;
    private RuntimeException refus;

    @Etantdonné("la visite d'hier chez Louise Tremblay au {string}, assignée à {string}")
    public void visite(String lieu, String intervenante) {
        monde = new MondeDesPreuvesDeConfirmation();
        assertThat(lieu).isEqualTo(MondeDesPreuvesDeConfirmation.LIEU);
        assertThat(monde.visite.intervenants()).containsExactly(intervenante);
    }

    @Etantdonné("l'établissement active {string}")
    public void activer(String parametres) {
        Arrays.stream(parametres.split(", ")).forEach(parametre -> monde.parametres.put(parametre, "true"));
    }

    @Etantdonné("la tolérance de géolocalisation est de {int} m")
    public void tolerance(int metres) {
        monde.parametres.put(ReglesDesServicesRendusDeLEtablissement.TOLERANCE_DE_GEOLOCALISATION,
                String.valueOf(metres));
    }

    @Etantdonné("l'arrondi de la distance est de {int} m")
    public void arrondi(int metres) {
        monde.parametres.put(ReglesDesServicesRendusDeLEtablissement.ARRONDI_DE_LA_DISTANCE, String.valueOf(metres));
    }

    @Etantdonné("le fournisseur de signature ne répond plus")
    public void fournisseurInjoignable() {
        monde.fournisseur.rendreIndisponible();
    }

    @Etantdonné("{string} n'a pas la permission de recueillir la signature")
    public void sansPermission(String qui) {
        monde.retirer(qui, "services-rendus.services.recueillir-la-signature-de-l-usager");
    }

    @Etantdonné("{string} a fait signer {string} en qualité {string} d'un tracé")
    public void aFaitSigner(String qui, String signataire, String qualite) {
        faireSigner(qui, signataire, qualite);
        assertThat(refus).isNull();
    }

    @Quand("{string} consulte la visite")
    public void consulter(String qui) {
        vue = monde.confirmer.consulter(monde.personne(qui), monde.visite.identifiant().toString());
    }

    @Quand("{string} fait signer {string} en qualité {string} d'un tracé")
    public void faireSigner(String qui, String signataire, String qualite) {
        confirmer(qui, ModeDeConfirmation.SIGNATURE_DE_L_USAGER, new CommandePreuve(
                new CommandePreuve.SignatureRecueillie(signataire, qualite, MondeDesPreuvesDeConfirmation.TRACE), null,
                null));
    }

    @Quand("{string} fait signer {string} en qualité {string} par son nom tapé")
    public void nomTape(String qui, String signataire, String qualite) {
        confirmer(qui, ModeDeConfirmation.SIGNATURE_DE_L_USAGER, new CommandePreuve(
                new CommandePreuve.SignatureRecueillie(signataire, qualite, null), null, null));
    }

    @Quand("{string} confirme à {int} m du lieu")
    public void surPlace(String qui, int metres) {
        double latitude = MondeDesPreuvesDeConfirmation.DOMICILE.latitude() + metres / 111_195.0;
        confirmer(qui, ModeDeConfirmation.GEOLOCALISATION, new CommandePreuve(null,
                new CommandePreuve.PositionRelevee(latitude, MondeDesPreuvesDeConfirmation.DOMICILE.longitude(), 10.0,
                        null), null));
    }

    @Quand("{string} confirme sans position, l'appareil disant {string}")
    public void sansPosition(String qui, String raison) {
        confirmer(qui, ModeDeConfirmation.GEOLOCALISATION, new CommandePreuve(null,
                new CommandePreuve.PositionRelevee(null, null, null, raison), null));
    }

    @Quand("{string} consigne un appel d'hier à {string}, joint, avec {string}, issue {string}")
    public void appelJoint(String qui, String heure, String interlocuteur, String issue) {
        confirmer(qui, ModeDeConfirmation.APPEL_DE_CONFIRMATION, new CommandePreuve(null, null,
                new CommandePreuve.AppelConsigne(MondeDesPreuvesDeConfirmation.HIER.atTime(LocalTime.parse(heure)),
                        true, interlocuteur, issue)));
    }

    @Quand("{string} consigne un appel de demain à {string}, non joint, issue {string}")
    public void appelAVenir(String qui, String heure, String issue) {
        confirmer(qui, ModeDeConfirmation.APPEL_DE_CONFIRMATION, new CommandePreuve(null, null,
                new CommandePreuve.AppelConsigne(MondeDesPreuvesDeConfirmation.HIER.plusDays(2)
                        .atTime(LocalTime.parse(heure)), false, null, issue)));
    }

    @Quand("{string} propose une correction par signature de l'usager")
    public void corriger(String qui) {
        CommandeConstat parSignature = new CommandeConstat(ModeDeConfirmation.SIGNATURE_DE_L_USAGER, null,
                monde.valeur(ReferentielsDesServicesRendus.STATUT, "PARTIELLEMENT_REALISE"), null,
                MondeDesPreuvesDeConfirmation.HIER.atTime(9, 5), MondeDesPreuvesDeConfirmation.HIER.atTime(9, 35), null,
                null, List.of(), monde.valeur(ReferentielsDesServicesRendus.MOTIF, "AUTRE"), "Écourtée",
                new CommandePreuve(new CommandePreuve.SignatureRecueillie("Louise Tremblay", "USAGER",
                        MondeDesPreuvesDeConfirmation.TRACE), null, null));
        tenter(() -> monde.corriger.proposer(monde.personne(qui), vue.serviceRendu().identifiant(),
                new CommandeCorrection(parSignature, "Écourtée")));
    }

    @Alors("les mécanismes offerts sont {string}")
    public void offerts(String mecanismes) {
        assertThat(vue.mecanismes()).containsExactly(mecanismes.split(", "));
    }

    @Alors("la visite est confirmée par {string}")
    public void confirmee(String mecanisme) {
        assertThat(refus).isNull();
        assertThat(version().mecanisme()).isEqualTo(mecanisme);
    }

    @Alors("le récapitulatif signé cite {string} et {string}")
    public void recapitulatif(String usager, String trace) {
        assertThat(preuve().signature().recapitulatif()).contains(usager, trace);
    }

    @Alors("le sceau du fournisseur est intègre et seule son empreinte a été transmise")
    public void scelle() {
        assertThat(preuve().signature().integre()).isTrue();
        assertThat(monde.empreintesTransmises).containsExactly(preuve().signature().empreinte());
    }

    @Alors("la preuve n'a pas de tracé et le récapitulatif finit par {string}")
    public void sansTrace(String fin) {
        assertThat(preuve().signature().trace()).isNull();
        assertThat(preuve().signature().qualite()).isEqualTo("REPRESENTANT");
        assertThat(preuve().signature().recapitulatif()).endsWith(fin);
    }

    @Alors("le sceau de la signature de l'usager est indisponible")
    public void indisponible() {
        assertThat(refus).isInstanceOf(SignatureElectroniqueIndisponible.class);
    }

    @Alors("la visite n'a pas de service rendu")
    public void sansService() {
        assertThat(monde.confirmer.consulter(monde.personne("inf.a"), monde.visite.identifiant().toString())
                .serviceRendu()).isNull();
    }

    @Alors("le constat de position est {string} à {int} m pour une tolérance de {int} m")
    public void constat(String constat, int distance, int tolerance) {
        assertThat(preuve().position().constat()).isEqualTo(constat);
        assertThat(preuve().position().distanceMetres()).isEqualTo(distance);
        assertThat(preuve().position().toleranceMetres()).isEqualTo(tolerance);
    }

    @Alors("le constat de position est {string}, sans distance")
    public void constatSansDistance(String constat) {
        assertThat(preuve().position().constat()).isEqualTo(constat);
        assertThat(preuve().position().distanceMetres()).isNull();
    }

    @Alors("la preuve ne contient aucune coordonnée")
    public void sansCoordonnees() {
        assertThat(preuve().toString()).doesNotContain(String.valueOf(MondeDesPreuvesDeConfirmation.DOMICILE
                .latitude()).substring(0, 5));
    }

    @Alors("l'appel consigné par {string} est joint, avec {string}, issue {string}")
    public void appel(String qui, String interlocuteur, String issue) {
        assertThat(version().auteur()).isEqualTo(qui);
        assertThat(preuve().appel().joint()).isTrue();
        assertThat(preuve().appel().interlocuteur()).isEqualTo(interlocuteur);
        assertThat(preuve().appel().issue()).isEqualTo(issue);
    }

    @Alors("la confirmation est refusée : {string}")
    public void refusee(String motif) {
        assertThat(refus).isNotNull().hasMessageContaining(motif);
    }

    @Alors("le mécanisme lui est refusé")
    public void accesRefuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    private void confirmer(String qui, ModeDeConfirmation mode, CommandePreuve preuve) {
        CommandeConstat commande = new CommandeConstat(mode, null,
                monde.valeur(ReferentielsDesServicesRendus.STATUT, "REALISE"), null,
                MondeDesPreuvesDeConfirmation.HIER.atTime(9, 5), MondeDesPreuvesDeConfirmation.HIER.atTime(9, 55), null,
                null, List.of(), null, null, preuve);
        tenter(() -> monde.confirmer.confirmer(monde.personne(qui), monde.visite.identifiant().toString(), commande));
    }

    private void tenter(java.util.function.Supplier<VueOccurrence> geste) {
        refus = null;
        try {
            vue = geste.get();
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }

    private VueVersion version() {
        return vue.serviceRendu().versions().getFirst();
    }

    private VuePreuve preuve() {
        return version().preuve();
    }
}
