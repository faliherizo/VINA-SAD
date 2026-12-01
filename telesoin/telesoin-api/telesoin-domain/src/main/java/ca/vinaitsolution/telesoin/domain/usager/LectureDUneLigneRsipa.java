package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * La lecture d'une ligne d'un fichier du RSIPA (ADR-0177) : son évaluation, ou le premier motif qui la fait rejeter.
 * Les renseignements se lisent dans l'ordre où une personne les vérifierait : qui, quand, quel profil, puis le reste.
 */
final class LectureDUneLigneRsipa {

    static final int LONGUEUR_MAXIMALE = 4_000;
    static final int NOM_MAXIMAL = 120;
    /** Un identifiant source commence par une lettre ou un chiffre : jamais par un signe de formule. */
    private static final Pattern IDENTIFIANT_SOURCE = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,63}");

    private final Map<ChampRsipa, Integer> rangs;
    private final FormatDImportRsipa.Structure structure;
    private final LocalDate aujourdHui;

    LectureDUneLigneRsipa(Map<ChampRsipa, Integer> rangs, FormatDImportRsipa.Structure structure,
                          LocalDate aujourdHui) {
        this.rangs = Map.copyOf(rangs);
        this.structure = structure;
        this.aujourdHui = aujourdHui;
    }

    LigneRsipa lire(int numero, String ligne) {
        Optional<List<String>> cellules = ligne.length() > LONGUEUR_MAXIMALE ? Optional.empty()
                : DecoupageRsipa.decouper(ligne, structure.separateur().signe());
        if (cellules.isEmpty()) {
            return LigneRsipa.rejetee(numero, MotifRsipa.LIGNE_ILLISIBLE);
        }
        try {
            return LigneRsipa.lue(numero, evaluation(cellules.get()));
        } catch (Rejet rejet) {
            return LigneRsipa.rejetee(numero, rejet.motif);
        }
    }

    private EvaluationRsipaLue evaluation(List<String> cellules) {
        EvaluationRsipaLue.Identification identification = identification(cellules);
        return new EvaluationRsipaLue(identification, new ContenuDEvaluationRsipa(date(cellules),
                profil(cellules), score(cellules), new ContenuDEvaluationRsipa.Precisions(
                        texte(cellules, ChampRsipa.TYPE_EVALUATION, ContenuDEvaluationRsipa.Precisions.TYPE_MAXIMAL),
                        texte(cellules, ChampRsipa.NUMERO_EVALUATION, ContenuDEvaluationRsipa.Precisions.NUMERO_MAXIMAL),
                        texte(cellules, ChampRsipa.SOMMAIRE_OEMC, ContenuDEvaluationRsipa.Precisions.SOMMAIRE_MAXIMAL))));
    }

    private EvaluationRsipaLue.Identification identification(List<String> cellules) {
        Optional<NumeroAssuranceMaladie> nam = cellule(cellules, ChampRsipa.NAM).map(valeur -> {
            exiger(NumeroAssuranceMaladie.estValide(valeur), MotifRsipa.NAM_INVALIDE);
            return new NumeroAssuranceMaladie(valeur);
        });
        Optional<String> identifiant = cellule(cellules, ChampRsipa.IDENTIFIANT_SOURCE);
        exiger(identifiant.filter(valeur -> !IDENTIFIANT_SOURCE.matcher(valeur).matches()).isEmpty(),
                MotifRsipa.IDENTIFIANT_SOURCE_INVALIDE);
        Optional<String> nom = texte(cellules, ChampRsipa.NOM, NOM_MAXIMAL);
        exiger(nam.isPresent() || identifiant.isPresent(), MotifRsipa.IDENTIFIANT_ABSENT);
        return new EvaluationRsipaLue.Identification(nam, identifiant, nom);
    }

    private LocalDate date(List<String> cellules) {
        String texte = cellule(cellules, ChampRsipa.DATE_EVALUATION).orElseThrow(() -> new Rejet(MotifRsipa.DATE_ABSENTE));
        LocalDate jour = structure.dates().lire(texte).orElseThrow(() -> new Rejet(MotifRsipa.DATE_ILLISIBLE));
        exiger(!jour.isAfter(aujourdHui), MotifRsipa.DATE_FUTURE);
        return jour;
    }

    private ProfilIsoSmaf profil(List<String> cellules) {
        String texte = cellule(cellules, ChampRsipa.PROFIL_ISO_SMAF)
                .orElseThrow(() -> new Rejet(MotifRsipa.PROFIL_ABSENT));
        return ProfilIsoSmaf.lire(texte).orElseThrow(() -> new Rejet(MotifRsipa.PROFIL_INVALIDE));
    }

    private Optional<ScoreSmaf> score(List<String> cellules) {
        return cellule(cellules, ChampRsipa.SCORE_SMAF).map(texte -> ScoreSmaf.lire(texte)
                .orElseThrow(() -> new Rejet(MotifRsipa.SCORE_INVALIDE)));
    }

    private Optional<String> texte(List<String> cellules, ChampRsipa champ, int maximum) {
        Optional<String> texte = cellule(cellules, champ);
        texte.ifPresent(valeur -> {
            exiger(!TexteRsipa.commenceParUneFormule(valeur), MotifRsipa.FORMULE_DE_TABLEUR);
            exiger(!TexteRsipa.aUnControle(valeur), MotifRsipa.LIGNE_ILLISIBLE);
            exiger(valeur.length() <= maximum, MotifRsipa.TEXTE_TROP_LONG);
        });
        return texte;
    }

    /** La cellule du renseignement, sans ses blancs; vide si le format ne la nomme pas ou si elle est vide. */
    private Optional<String> cellule(List<String> cellules, ChampRsipa champ) {
        Integer rang = rangs.get(champ);
        return Optional.ofNullable(rang).filter(position -> position < cellules.size()).map(cellules::get)
                .map(String::strip).filter(valeur -> !valeur.isEmpty());
    }

    private static void exiger(boolean condition, MotifRsipa motif) {
        if (!condition) {
            throw new Rejet(motif);
        }
    }

    /**
     * Le rejet d'une ligne, rattrapé aussitôt par {@link #lire} : il ne quitte jamais cette classe. Sans trace de pile —
     * un rejet de ligne est un résultat attendu, non une panne.
     */
    private static final class Rejet extends RuntimeException {

        private final transient MotifRsipa motif;

        Rejet(MotifRsipa motif) {
            super(motif.name(), null, false, false);
            this.motif = motif;
        }
    }
}
