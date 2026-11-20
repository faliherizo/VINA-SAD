package ca.vinaitsolution.telesoin.domain.bdd.exercice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.exercice.ChampDExerciceNonAutorise;
import ca.vinaitsolution.telesoin.domain.exercice.ChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.MotifDeCorrection;
import ca.vinaitsolution.telesoin.domain.exercice.MouvementDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.intervention.AddendaDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.CorrectionDeFiche;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Étapes de « Consignation par champ d'exercice » (US-421, lot D2, CE-01 à CE-15). Les instants sont
 * fixes, et les champs d'exercice des identifiants opaques nommés par l'essai : le domaine ne lit ni
 * horloge ni code de profession.
 */
public class EtapesDeLaConsignationParChampDExercice {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager RITA = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantValeur VISITE = new IdentifiantValeur(UUID.randomUUID());
    private static final SignatureDeVersion ADMIN =
            new SignatureDeVersion("admin.bdd", Instant.parse("2026-11-19T12:00:00Z"));
    private static final Map<String, IdentifiantValeur> CHAMPS = Map.of(
            "INFIRMIERE", new IdentifiantValeur(UUID.randomUUID()),
            "TRAVAIL_SOCIAL", new IdentifiantValeur(UUID.randomUUID()));

    private RegleDeConsignation regle;
    private Boolean ouverte;
    private final List<MouvementDExercice> mouvements = new ArrayList<>();
    private ChampsDExercice champs;
    private MotifDeCorrection motif;
    private Throwable refus;
    private NoteIntervention note;
    private NoteIntervention rectification;
    private AddendaDeNote addenda;
    private ReponseQuestionnaire originale;
    private CorrectionDeFiche correction;

    @Etantdonné("aucune règle définie pour le type de note")
    public void aucuneRegle() {
        regle = RegleDeConsignation.parDefaut(ICI, NatureDeConsignation.TYPE_DE_NOTE, VISITE.valeur().toString());
    }

    @Etantdonné("une règle qui réserve le type de note au champ {string}")
    public void regleReservee(String champ) {
        regle = new RegleDeConsignation(ICI, NatureDeConsignation.TYPE_DE_NOTE, VISITE.valeur().toString(),
                Set.of(CHAMPS.get(champ)), true, Optional.of(ADMIN));
    }

    @Etantdonné("une règle dont le motif de correction est exigé")
    public void motifExige() {
        regle = new RegleDeConsignation(ICI, NatureDeConsignation.TYPE_DE_NOTE, VISITE.valeur().toString(), Set.of(),
                true, Optional.of(ADMIN));
    }

    @Etantdonné("une règle dont le motif de correction est facultatif")
    public void motifFacultatif() {
        regle = new RegleDeConsignation(ICI, NatureDeConsignation.TYPE_DE_NOTE, VISITE.valeur().toString(), Set.of(),
                false, Optional.of(ADMIN));
    }

    @Quand("un compte sans champ d'exercice veut consigner ce type")
    public void sansChamp() {
        consigner(ChampsDExercice.aucun());
    }

    @Quand("un compte des champs {string} veut consigner ce type")
    public void desChamps(String liste) {
        consigner(new ChampsDExercice(Arrays.stream(liste.split(",")).map(String::strip)
                .filter(code -> !code.isEmpty()).map(CHAMPS::get).collect(Collectors.toSet())));
    }

    private void consigner(ChampsDExercice duCompte) {
        refus = catchThrowable(() -> regle.exigerOuverteA(duCompte));
        ouverte = refus == null;
        assertThat(ouverte).isEqualTo(regle.estOuverteA(duCompte));
    }

    @Alors("la consignation lui est ouverte")
    public void estOuverte() {
        assertThat(ouverte).isTrue();
    }

    @Alors("la consignation lui est refusée")
    public void estRefusee() {
        assertThat(ouverte).isFalse();
        assertThat(refus).isInstanceOf(ChampDExerciceNonAutorise.class);
    }

    @Alors("le motif de correction est exigé")
    public void exige() {
        assertThat(regle.motifDeCorrectionExige()).isTrue();
        assertThat(regle.estParDefaut()).isTrue();
    }

    @Etantdonné("l'attribution du champ {string}")
    public void attribution(String champ) {
        mouvements.add(new MouvementDExercice(ICI, "ts.bdd", CHAMPS.get(champ), true, ADMIN));
    }

    @Etantdonné("le retrait du champ {string}")
    public void retrait(String champ) {
        mouvements.add(new MouvementDExercice(ICI, "ts.bdd", CHAMPS.get(champ), false, ADMIN));
    }

    @Quand("les mouvements du compte sont rejoués")
    public void rejouer() {
        champs = ChampsDExercice.rejouer(mouvements);
    }

    @Alors("le compte détient le seul champ {string}")
    public void seulChamp(String champ) {
        assertThat(champs.valeurs()).containsExactly(CHAMPS.get(champ));
    }

    @Quand("une correction est motivée par {string}")
    public void motive(String saisi) {
        motiver(saisi);
    }

    @Quand("une correction est motivée par {int} caractères")
    public void motiveLongueur(int longueur) {
        motiver("m".repeat(longueur));
    }

    private void motiver(String saisi) {
        motif = null;
        refus = catchThrowable(() -> motif = regle.motif(saisi));
    }

    @Alors("la correction est refusée")
    public void correctionRefusee() {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class);
    }

    @Alors("le motif retenu est {string}")
    public void motifRetenu(String attendu) {
        assertThat(motif.texte()).contains(attendu);
    }

    @Alors("aucun motif n'est retenu")
    public void aucunMotif() {
        assertThat(refus).isNull();
        assertThat(motif.texte()).isEmpty();
    }

    @Etantdonné("une note réalisée le {string} et consignée {int} heures plus tard")
    public void note(String realisee, int heures) {
        Instant le = Instant.parse(realisee);
        note = NoteIntervention.consigner(RITA, ICI, VISITE, "Visite à domicile : plaie propre.",
                Duration.ofMinutes(30), null, "inf.tremblay", le, le.plus(Duration.ofHours(heures)));
    }

    @Alors("la note est non tardive au seuil de {int} heures")
    public void nonTardive(int heures) {
        assertThat(note.estTardive(Duration.ofHours(heures))).isFalse();
    }

    @Alors("la note est tardive au seuil de {int} heures")
    public void tardive(int heures) {
        assertThat(note.estTardive(Duration.ofHours(heures))).isTrue();
        assertThat(note.delaiDeConsignation()).isGreaterThan(Duration.ofHours(heures));
    }

    @Quand("la note est rectifiée avec le motif {string}")
    public void rectifier(String saisi) {
        RegleDeConsignation parDefaut = RegleDeConsignation.parDefaut(ICI, NatureDeConsignation.TYPE_DE_NOTE,
                VISITE.valeur().toString());
        rectification = note.rectifier("Visite à domicile : plaie rouge.", parDefaut.motif(saisi), "inf.lavoie",
                note.consigneeA().plus(Duration.ofDays(2)));
    }

    @Quand("la note est rectifiée sans motif")
    public void rectifierSansMotif() {
        rectification = note.rectifier("Visite à domicile : plaie rouge.", regle.motif(null), "inf.lavoie",
                note.consigneeA().plus(Duration.ofHours(1)));
    }

    @Alors("la rectification est non tardive au seuil de {int} heures")
    public void rectificationNonTardive(int heures) {
        assertThat(rectification.estTardive(Duration.ofHours(heures))).isFalse();
    }

    @Alors("la rectification désigne la note d'origine, sans motif")
    public void rectificationSansMotif() {
        assertThat(rectification.noteRectifiee()).isEqualTo(note.identifiant());
        assertThat(rectification.motifRectification()).isNull();
    }

    @Quand("{string} y ajoute l'addenda {string}")
    public void ajouterAddenda(String auteur, String texte) {
        addenda = null;
        refus = catchThrowable(() -> addenda = note.completer(texte, auteur, note.consigneeA().plusSeconds(600)));
    }

    @Quand("{string} y ajoute un addenda daté d'avant la note")
    public void addendaAnterieur(String auteur) {
        refus = catchThrowable(() -> note.completer("Précision", auteur, note.consigneeA().minusSeconds(1)));
    }

    @Alors("l'addenda est rattaché à la note, au même usager et au même établissement")
    public void addendaRattache() {
        assertThat(addenda.note()).isEqualTo(note.identifiant());
        assertThat(addenda.usager()).isEqualTo(note.usager());
        assertThat(addenda.etablissement()).isEqualTo(note.etablissement());
        assertThat(addenda.auteur()).isEqualTo("inf.lavoie");
    }

    @Alors("la note reste non rectifiée et inchangée")
    public void noteInchangee() {
        assertThat(note.estRectification()).isFalse();
        assertThat(note.resume()).isEqualTo("Visite à domicile : plaie propre.");
    }

    @Alors("l'ajout est refusé")
    public void ajoutRefuse() {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class);
    }

    @Etantdonné("une fiche {string} version {int} remplie avec le risque {string}")
    public void fiche(String code, int version, String risque) {
        originale = fiche(code, version, risque, Instant.parse("2026-11-18T10:00:00Z"));
    }

    @Quand("elle est corrigée par une fiche {string} version {int} au risque {string}, motivée par {string}")
    public void corriger(String code, int version, String risque, String saisi) {
        RegleDeConsignation parDefaut = RegleDeConsignation.parDefaut(ICI, NatureDeConsignation.FICHE_DE_FORMULAIRE,
                code);
        ReponseQuestionnaire corrective = fiche(code, version, risque, Instant.parse("2026-11-19T10:00:00Z"));
        correction = null;
        refus = catchThrowable(() -> correction = CorrectionDeFiche.corriger(originale, corrective,
                parDefaut.motif(saisi)));
    }

    @Alors("la correction lie l'originale à la corrective, avec le motif {string}")
    public void correctionLiee(String attendu) {
        assertThat(correction.ficheCorrigee()).isEqualTo(originale.identifiant());
        assertThat(correction.ficheCorrective()).isNotEqualTo(originale.identifiant());
        assertThat(correction.motif()).isEqualTo(attendu);
    }

    @Alors("la correction de la fiche est refusée")
    public void correctionDeFicheRefusee() {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class);
        assertThat(correction).isNull();
    }

    private static ReponseQuestionnaire fiche(String code, int version, String risque, Instant le) {
        return new ReponseQuestionnaire(UUID.randomUUID(), RITA, ICI, code, version, le, "inf.tremblay",
                ModeCollecte.SAISIE_INTERVENANT, Map.of("RISQUE", risque));
    }
}
