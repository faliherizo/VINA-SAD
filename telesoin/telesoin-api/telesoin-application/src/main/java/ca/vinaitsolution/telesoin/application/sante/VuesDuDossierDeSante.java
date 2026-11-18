package ca.vinaitsolution.telesoin.application.sante;

import java.util.function.Function;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.ProblemeDeSante;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergiqueDuDossier;
import java.time.Instant;
import java.util.List;

/**
 * Vues du dossier de santé servies aux écrans.
 *
 * <p>Regroupées ici plutôt qu'éparpillées dans chaque cas d'utilisation : les mêmes lignes
 * apparaissent dans le volet, dans la chronologie et dans l'espace de l'usager, et trois définitions
 * finiraient par diverger — c'est ainsi qu'un écran affiche une criticité que l'autre ignore.
 *
 * <p>Aucun agrégat ne traverse cette frontière : les vues sont des enregistrements plats de chaînes
 * et de dates, directement sérialisables, ce qui empêche un contrôleur d'appeler par mégarde une
 * méthode de mutation du domaine.
 */
public final class VuesDuDossierDeSante {

    private VuesDuDossierDeSante() {
    }

    public record VueProbleme(String identifiant, String libelle, String systemeDeCodage, String code,
                              Instant constateA, String statut, String statutLibelle, Instant resoluA,
                              String resoluPar, String precision, String consignePar,
                              Instant consigneA, String motifDErreur, boolean actif) {
    }

    public record VueAllergie(String identifiant, String substance, String categorie,
                              String categorieLibelle, String criticite, String criticiteLibelle,
                              int gravite, String reaction, String statut, String statutLibelle,
                              boolean opposable, Instant consigneeA, String consigneePar,
                              Instant reviseeA, String reviseePar, String motifDeRevision) {
    }

    public record VueStatutAllergique(String etat, String libelle, boolean questionPosee,
                                      Instant declareA, String declarePar) {
    }

    public record VueMedication(String identifiant, String codeProduit, String denomination,
                                String posologie, String voie, String voieLibelle, String source,
                                String sourceLibelle, String prescripteur, Instant debutA,
                                Instant finA, String motifDArret, String arreteePar, boolean active,
                                boolean derogee, String derogationAllergie, Instant consigneeA,
                                String consigneePar) {
    }

    public record VueSignesVitaux(List<String> lignes) {
    }

    public record VueConsultation(String identifiant, String type, String typeLibelle, String motif,
                                  Instant realiseeA, Instant consigneeA, String auteur,
                                  VueSignesVitaux signesVitaux, String referentielCode,
                                  String referentielTitre, Integer referentielVersion,
                                  String statut, String statutLibelle, String constat,
                                  String niveauDUrgence, String niveauDUrgenceLibelle, String suite,
                                  Instant closeA, List<String> problemesFiges,
                                  List<String> medicationFigee, List<String> allergiesFigees,
                                  String consultationRectifiee, String rectifieePar,
                                  boolean faitFoi) {
    }

    static VueProbleme versVue(ProblemeDeSante probleme) {
        return new VueProbleme(
                probleme.identifiant().toString(),
                probleme.libelle(),
                probleme.codification().map(codification -> codification.systeme().libelle())
                        .orElse(null),
                probleme.codification().map(codification -> codification.code()).orElse(null),
                probleme.constateA(),
                probleme.statut().name(),
                probleme.statut().libelle(),
                probleme.resoluA().orElse(null),
                probleme.resoluPar().orElse(null),
                probleme.precision().orElse(null),
                probleme.consignePar(),
                probleme.consigneA(),
                probleme.motifDErreur().orElse(null),
                probleme.estActif());
    }

    static VueAllergie versVue(AllergieOuIntolerance allergie) {
        return new VueAllergie(
                allergie.identifiant().toString(),
                allergie.substance(),
                allergie.categorie().name(),
                allergie.categorie().libelle(),
                allergie.criticite().name(),
                allergie.criticite().libelle(),
                allergie.criticite().gravite(),
                allergie.reaction().orElse(null),
                allergie.statut().name(),
                allergie.statut().libelle(),
                allergie.statut().estOpposable(),
                allergie.consigneeA(),
                allergie.consigneePar(),
                allergie.reviseeA().orElse(null),
                allergie.reviseePar().orElse(null),
                allergie.motifDeRevision().orElse(null));
    }

    static VueStatutAllergique versVue(StatutAllergiqueDuDossier statut) {
        return new VueStatutAllergique(statut.etat().name(), statut.etat().libelle(),
                statut.laQuestionAEtePosee(), statut.declareA(), statut.declarePar());
    }

    static VueMedication versVue(LigneDeMedication ligne, Function<IdentifiantValeur, ValeurDeReferentiel> voies) {
        return new VueMedication(
                ligne.identifiant().toString(),
                ligne.codeProduit().orElse(null),
                ligne.denominationSaisie(),
                ligne.posologie(),
                ligne.voie().valeur().toString(),
                voies.apply(ligne.voie()).libelles().francais(),
                ligne.source().name(),
                ligne.source().libelle(),
                ligne.prescripteur().orElse(null),
                ligne.debutA(),
                ligne.finA().orElse(null),
                ligne.motifDArret().orElse(null),
                ligne.arreteePar().orElse(null),
                ligne.estActive(),
                ligne.estDerogee(),
                ligne.derogationAllergie().orElse(null),
                ligne.consigneeA(),
                ligne.consigneePar());
    }

    static VueConsultation versVue(Consultation consultation, LibellesDesConsultations libelles) {
        return new VueConsultation(
                consultation.identifiant().toString(),
                consultation.type().valeur().toString(),
                libelles.type(consultation.type()),
                consultation.motif(),
                consultation.realiseeA(),
                consultation.consigneeA(),
                consultation.auteur(),
                new VueSignesVitaux(consultation.signesVitaux().lignesLisibles(libelles::voie)),
                consultation.referentiel().map(Consultation.ReferentielApplique::code).orElse(null),
                consultation.referentiel().map(Consultation.ReferentielApplique::titre).orElse(null),
                consultation.referentiel().map(Consultation.ReferentielApplique::version)
                        .orElse(null),
                consultation.statut().name(),
                consultation.statut().libelle(),
                consultation.constat().orElse(null),
                consultation.niveauDUrgence().map(Enum::name).orElse(null),
                consultation.niveauDUrgence()
                        .map(niveau -> niveau.libelle()).orElse(null),
                consultation.suite().orElse(null),
                consultation.closeA().orElse(null),
                consultation.contexteFige().map(Consultation.ContexteFige::problemesActifs)
                        .orElse(List.of()),
                consultation.contexteFige().map(Consultation.ContexteFige::medicationActive)
                        .orElse(List.of()),
                consultation.contexteFige().map(Consultation.ContexteFige::allergies)
                        .orElse(List.of()),
                consultation.consultationRectifiee().map(UuidTexte::de).orElse(null),
                consultation.rectifieePar().map(UuidTexte::de).orElse(null),
                consultation.faitFoi());
    }

    /** Conversion d'identifiant en texte, isolée pour ne pas répéter la même lambda six fois. */
    private static final class UuidTexte {

        private UuidTexte() {
        }

        static String de(java.util.UUID identifiant) {
            return identifiant.toString();
        }
    }
}
