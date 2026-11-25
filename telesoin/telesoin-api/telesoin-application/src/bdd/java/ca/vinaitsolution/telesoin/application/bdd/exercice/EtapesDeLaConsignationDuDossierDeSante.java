package ca.vinaitsolution.telesoin.application.bdd.exercice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai;
import ca.vinaitsolution.telesoin.application.exercice.AdministrerLaConsignation;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLesVoletsPermis.VoletsPermis;
import ca.vinaitsolution.telesoin.domain.exercice.ChampDExerciceNonAutorise;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.ProblemeDeSante;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Volets du dossier de santé sous les règles de consignation » (US-452, CS-01 à CS-08), sur le banc
 * {@link ConsignationDEssai} : doubles en mémoire, horloge fixe.
 */
public class EtapesDeLaConsignationDuDossierDeSante {

    private ConsignationDEssai banc;
    private UUID probleme;
    private UUID ligne;
    private UUID consultation;
    private Throwable refus;

    @Etantdonné("un dossier de santé dont l'infirmière et la travailleuse sociale ont leur champ d'exercice reconnu")
    public void banc() {
        banc = new ConsignationDEssai().avecLesChampsAttribues();
    }

    @Etantdonné("l'administration a réservé le volet {string} au champ {string}")
    public void reserver(String nature, String champ) {
        banc.reserverLeVolet(NatureDeConsignation.valueOf(nature), champ);
    }

    @Etantdonné("un problème de santé consigné par l'infirmière")
    public void problemeConsigne() {
        probleme = banc.consignerUnProbleme(banc.infirmiere);
    }

    @Etantdonné("un médicament consigné par l'infirmière")
    public void medicamentConsigne() {
        ligne = banc.consignerUnMedicament(banc.infirmiere);
    }

    @Etantdonné("une consultation ouverte par l'infirmière")
    public void consultationOuverte() {
        consultation = banc.ouvrirUneConsultation(banc.infirmiere, null);
    }

    @Quand("la travailleuse sociale consigne un problème, une allergie, un médicament et une consultation")
    public void consigneTout() {
        refus = catchThrowable(() -> {
            banc.consignerUnProbleme(banc.travailleuseSociale);
            banc.consignerUneAllergie(banc.travailleuseSociale);
            banc.consignerUnMedicament(banc.travailleuseSociale);
            banc.ouvrirUneConsultation(banc.travailleuseSociale, null);
        });
    }

    @Quand("la travailleuse sociale consigne un problème de santé")
    public void consigneUnProbleme() {
        refus = catchThrowable(() -> banc.consignerUnProbleme(banc.travailleuseSociale));
    }

    @Quand("la travailleuse sociale résout ce problème")
    public void travailleuseResout() {
        refus = catchThrowable(() -> banc.resoudreLeProbleme(banc.travailleuseSociale, probleme));
    }

    @Quand("l'infirmière résout ce problème")
    public void infirmiereResout() {
        refus = catchThrowable(() -> banc.resoudreLeProbleme(banc.infirmiere, probleme));
    }

    @Quand("la travailleuse sociale retire ce problème")
    public void travailleuseRetire() {
        refus = catchThrowable(() -> banc.retirerLeProbleme(banc.travailleuseSociale, probleme));
    }

    @Quand("la travailleuse sociale déclare aucune allergie connue")
    public void aucuneAllergie() {
        refus = catchThrowable(() -> banc.declarerAucuneAllergie(banc.travailleuseSociale));
    }

    @Quand("la travailleuse sociale arrête ce médicament")
    public void arrete() {
        refus = catchThrowable(() -> banc.arreterLeMedicament(banc.travailleuseSociale, ligne));
    }

    @Quand("la travailleuse sociale conclut cette consultation")
    public void conclut() {
        refus = catchThrowable(() -> banc.conclureLaConsultation(banc.travailleuseSociale, consultation));
    }

    @Quand("l'administration règle le volet {string} avec la référence {string}")
    public void regleAvecReference(String nature, String reference) {
        refus = catchThrowable(() -> banc.administrer.definir(banc.administration,
                new AdministrerLaConsignation.Definition(NatureDeConsignation.valueOf(nature), reference,
                        Set.of(banc.profession("INFIRMIERE")), true)));
    }

    @Alors("rien n'est refusé")
    public void rienNestRefuse() {
        assertThat(refus).isNull();
    }

    @Alors("l'écriture est refusée avec le geste {string}")
    public void refusee(String geste) {
        assertThat(refus).isInstanceOf(ChampDExerciceNonAutorise.class)
                .hasMessageContaining("ne vous permet pas de " + geste);
    }

    @Alors("le dossier ne compte aucun problème actif")
    public void aucunProblemeActif() {
        assertThat(banc.problemes.duDossier(banc.infirmiere, banc.rita.identifiant()))
                .noneMatch(ProblemeDeSante::estActif);
    }

    @Alors("le médicament reste actif")
    public void resteActif() {
        assertThat(banc.medication.duDossier(banc.infirmiere, banc.rita.identifiant()))
                .allMatch(LigneDeMedication::estActive);
    }

    @Alors("la travailleuse sociale peut écrire les volets {string}")
    public void voletsDeLaTravailleuse(String volets) {
        assertThat(permis(banc.travailleuseSociale)).containsExactly(volets.split(","));
    }

    @Alors("l'infirmière peut écrire les volets {string}")
    public void voletsDeLInfirmiere(String volets) {
        assertThat(permis(banc.infirmiere)).containsExactly(volets.split(","));
    }

    @Alors("la règle du volet est refusée : {string}")
    public void regleRefusee(String raison) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(raison);
    }

    private List<String> permis(ContexteAutorisation qui) {
        VoletsPermis volets = banc.voletsPermis.executer(qui);
        List<String> noms = new ArrayList<>();
        if (volets.problemes()) {
            noms.add("problemes");
        }
        if (volets.allergies()) {
            noms.add("allergies");
        }
        if (volets.medication()) {
            noms.add("medication");
        }
        if (volets.consultations()) {
            noms.add("consultations");
        }
        return noms;
    }
}
