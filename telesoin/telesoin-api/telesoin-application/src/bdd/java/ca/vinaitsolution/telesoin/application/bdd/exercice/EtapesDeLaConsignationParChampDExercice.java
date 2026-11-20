package ca.vinaitsolution.telesoin.application.bdd.exercice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai;
import ca.vinaitsolution.telesoin.application.exercice.AdministrerLaConsignation;
import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.domain.exercice.ChampDExerciceNonAutorise;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Consigner selon son champ d'exercice » (US-421, lot D2, CE-01 à CE-11), sur le banc
 * {@link ConsignationDEssai} : doubles en mémoire, horloge fixe.
 */
public class EtapesDeLaConsignationParChampDExercice {

    private ConsignationDEssai banc;
    private String note;
    private Throwable refus;
    private List<String> typesPermis;
    private List<VersionQuestionnaire> offerts;
    private UUID ficheOriginale;
    private UUID ficheCorrective;

    @Etantdonné("une infirmière et une travailleuse sociale à qui l'administration a attribué leur champ d'exercice")
    public void banc() {
        banc = new ConsignationDEssai().avecLesChampsAttribues();
    }

    @Etantdonné("l'administration a réservé le type de note {string} au champ {string}")
    public void reserverLeType(String type, String champ) {
        banc.reserverLeType(type, champ, true);
    }

    @Etantdonné("l'administration a rendu le motif facultatif pour le type de note {string}")
    public void motifFacultatif(String type) {
        banc.reserverLeType(type, null, false);
    }

    @Etantdonné("l'administration a réservé le formulaire {string} au champ {string}")
    public void reserverLeFormulaire(String code, String champ) {
        banc.reserverLeFormulaire(code, champ, true);
    }

    @Etantdonné("l'infirmière a consigné une note de type {string}")
    public void noteConsignee(String type) {
        note = banc.consigner(banc.infirmiere, type, null);
    }

    @Etantdonné("l'infirmière a consigné une note réalisée il y a {int} jours")
    public void noteTardive(int jours) {
        note = banc.consigner(banc.infirmiere, "APPEL_TELEPHONIQUE",
                ConsignationDEssai.MAINTENANT.minus(Duration.ofDays(jours)));
    }

    @Quand("l'infirmière consigne une note de type {string}")
    public void infirmiereConsigne(String type) {
        refus = catchThrowable(() -> note = banc.consigner(banc.infirmiere, type, null));
    }

    @Quand("la travailleuse sociale consigne une note de type {string}")
    public void travailleuseConsigne(String type) {
        refus = catchThrowable(() -> note = banc.consigner(banc.travailleuseSociale, type, null));
    }

    @Alors("la note est consignée")
    public void consignee() {
        assertThat(refus).isNull();
        assertThat(banc.interventions.contenu).extracting(n -> n.identifiant().toString()).containsExactly(note);
    }

    @Alors("la consignation est refusée pour son champ d'exercice")
    public void refuseeParLeChamp() {
        assertThat(refus).isInstanceOf(ChampDExerciceNonAutorise.class);
    }

    @Alors("aucune note n'est écrite")
    public void aucuneNote() {
        assertThat(banc.interventions.contenu).isEmpty();
    }

    @Quand("la travailleuse sociale demande les types de note permis")
    public void typesPermis() {
        typesPermis = banc.documenter.typesPermis(banc.travailleuseSociale).stream()
                .map(DocumenterUneIntervention.VueTypePermis::code).toList();
    }

    @Alors("seuls les types {string} lui sont proposés")
    public void seulsTypes(String liste) {
        assertThat(typesPermis).containsExactlyElementsOf(Arrays.stream(liste.split(",")).map(String::strip).toList());
    }

    @Quand("l'infirmière rectifie cette note sans motif")
    public void rectifierSansMotif() {
        refus = catchThrowable(() -> note = banc.documenter.rectifier(banc.infirmiere, note,
                new DocumenterUneIntervention.Rectification("Appel de suivi : saturation à 91 %.", null)));
    }

    @Alors("la rectification est consignée sans motif")
    public void rectificationSansMotif() {
        assertThat(refus).isNull();
        assertThat(banc.interventions.contenu).filteredOn(n -> n.identifiant().toString().equals(note)).singleElement()
                .satisfies(n -> {
                    assertThat(n.estRectification()).isTrue();
                    assertThat(n.motifRectification()).isNull();
                });
    }

    @Alors("la rectification est refusée faute de motif")
    public void rectificationRefusee() {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif est obligatoire");
        assertThat(banc.interventions.contenu).hasSize(1);
    }

    @Quand("l'infirmière y ajoute l'addenda {string}")
    public void addenda(String texte) {
        banc.documenter.completer(banc.infirmiere, note, texte);
    }

    private DocumenterUneIntervention.VueNote noteRelue() {
        return banc.documenter.notesDe(banc.infirmiere, banc.rita.identifiant(), Pagination.premiere()).elements()
                .stream().filter(vue -> vue.identifiant().equals(note)).findFirst().orElseThrow();
    }

    @Alors("la note relue porte l'addenda {string} de {string}")
    public void noteAvecAddenda(String texte, String auteur) {
        assertThat(noteRelue().addenda()).singleElement().satisfies(addenda -> {
            assertThat(addenda.texte()).isEqualTo(texte);
            assertThat(addenda.auteur()).isEqualTo(auteur);
            assertThat(addenda.consigneA()).isEqualTo(ConsignationDEssai.MAINTENANT);
        });
    }

    @Alors("la note relue n'est pas rectifiée")
    public void nonRectifiee() {
        assertThat(noteRelue().noteRectifiee()).isNull();
        assertThat(banc.interventions.contenu).hasSize(1);
    }

    @Alors("la note relue est tardive, consignée {int} minutes après l'intervention")
    public void tardive(int minutes) {
        assertThat(noteRelue().tardive()).isTrue();
        assertThat(noteRelue().delaiDeConsignationMinutes()).isEqualTo(minutes);
    }

    @Quand("l'administration réserve le type de note {string} à un champ inconnu")
    public void champInconnu(String type) {
        refus = catchThrowable(() -> banc.administrer.definir(banc.administration,
                new AdministrerLaConsignation.Definition(NatureDeConsignation.TYPE_DE_NOTE,
                        banc.typeDeNote(type).toString(), Set.of(UUID.randomUUID()), true)));
    }

    @Quand("l'infirmière tente de réserver le type de note {string}")
    public void infirmiereDefinit(String type) {
        refus = catchThrowable(() -> banc.administrer.definir(banc.infirmiere,
                new AdministrerLaConsignation.Definition(NatureDeConsignation.TYPE_DE_NOTE,
                        banc.typeDeNote(type).toString(), Set.of(), true)));
    }

    @Alors("la définition est refusée : valeur introuvable")
    public void definitionIntrouvable() {
        assertThat(refus).isInstanceOf(RessourceIntrouvable.class);
        assertThat(banc.regles.definitions).isEmpty();
    }

    @Alors("la définition est refusée faute de droit")
    public void definitionSansDroit() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
        assertThat(banc.regles.definitions).isEmpty();
    }

    @Etantdonné("l'infirmière a rempli la grille de risque de chute")
    public void ficheRemplie() {
        ficheOriginale = banc.remplir.remplir(banc.infirmiere, new RemplirUnFormulaire.Commande(banc.rita.identifiant(),
                ConsignationDEssai.GRILLE, Map.of("CHUTE", "NON")));
    }

    @Quand("l'infirmière corrige la fiche avec le motif {string}")
    public void corriger(String motif) {
        ficheCorrective = banc.remplir.corriger(banc.infirmiere, new RemplirUnFormulaire.Correction(
                banc.rita.identifiant(), ficheOriginale, Map.of("CHUTE", "OUI"), motif));
    }

    private RemplirUnFormulaire.VueFiche fiche(UUID identifiant) {
        return banc.remplir.fiches(banc.infirmiere, banc.rita.identifiant()).stream()
                .filter(vue -> vue.identifiant().equals(identifiant)).findFirst().orElseThrow();
    }

    @Alors("l'originale est marquée corrigée par la nouvelle fiche")
    public void originaleCorrigee() {
        assertThat(fiche(ficheOriginale).corrigeePar()).isEqualTo(ficheCorrective);
        assertThat(fiche(ficheOriginale).reponses()).containsEntry("CHUTE", "NON");
    }

    @Alors("la nouvelle fiche corrige l'originale, avec le motif {string}")
    public void nouvelleLiee(String motif) {
        assertThat(fiche(ficheCorrective).ficheCorrigee()).isEqualTo(ficheOriginale);
        assertThat(fiche(ficheCorrective).motifCorrection()).isEqualTo(motif);
        assertThat(fiche(ficheCorrective).auteur()).isEqualTo("inf.essai");
    }

    @Quand("la travailleuse sociale demande les formulaires offerts")
    public void formulairesOfferts() {
        offerts = banc.remplir.offerts(banc.travailleuseSociale);
    }

    @Alors("aucun formulaire ne lui est offert")
    public void aucunOffert() {
        assertThat(offerts).isEmpty();
    }

    @Alors("la travailleuse sociale ne peut pas remplir la grille de risque de chute")
    public void nePeutPasRemplir() {
        assertThat(catchThrowable(() -> banc.remplir.remplir(banc.travailleuseSociale, new RemplirUnFormulaire.Commande(
                banc.rita.identifiant(), ConsignationDEssai.GRILLE, Map.of("CHUTE", "NON")))))
                .isInstanceOf(ChampDExerciceNonAutorise.class);
    }
}
