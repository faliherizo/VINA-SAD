package ca.vinaitsolution.telesoin.domain.bdd.usager;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.CandidatsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.ChampRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipaLue;
import ca.vinaitsolution.telesoin.domain.usager.FichierRsipa;
import ca.vinaitsolution.telesoin.domain.usager.FormatDImportRsipa;
import ca.vinaitsolution.telesoin.domain.usager.IssueRsipa;
import ca.vinaitsolution.telesoin.domain.usager.LectureDuFichierRsipa;
import ca.vinaitsolution.telesoin.domain.usager.LigneRsipa;
import ca.vinaitsolution.telesoin.domain.usager.RapportRsipa;
import ca.vinaitsolution.telesoin.domain.usager.UsagerApparie;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Évaluations du RSIPA lues d'un fichier CSV » (US-557, CE-01 à CE-11). Le jour de l'établissement est
 * fixé; les usagers et les décisions sont fictifs, leurs identifiants tirés de compteurs.
 */
public class EtapesDesEvaluationsDuRsipa {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 1);
    private static final String ENTETE = "NAM;NO_USAGER_RSIPA;NOM;DATE_EVALUATION;PROFIL_ISO_SMAF;SCORE_SMAF;"
            + "TYPE_EVALUATION;NO_EVALUATION;SOMMAIRE_OEMC";

    private final Map<String, UsagerApparie> parPrenom = new LinkedHashMap<>();
    private final Set<String> dejaVersees = new HashSet<>();
    private CandidatsRsipa candidats;
    private RapportRsipa rapport;
    private List<RapportRsipa.AVerser> versees;
    private RegleMetierViolee refus;

    @Etantdonné("les usagers RSIPA Louise Tremblay {string} {string} et Marc Gagnon {string} {string}")
    public void usagers(String namLouise, String rsipaLouise, String namMarc, String rsipaMarc) {
        UsagerApparie louise = new UsagerApparie(new IdentifiantUsager(new UUID(557, 1)), "Tremblay", "Louise",
                LocalDate.of(1948, 3, 12));
        UsagerApparie marc = new UsagerApparie(new IdentifiantUsager(new UUID(557, 2)), "Gagnon", "Marc",
                LocalDate.of(1952, 6, 15));
        parPrenom.put("Louise", louise);
        parPrenom.put("Marc", marc);
        candidats = new CandidatsRsipa(Map.of(new NumeroAssuranceMaladie(namLouise), louise,
                new NumeroAssuranceMaladie(namMarc), marc), Map.of(rsipaLouise, List.of(louise), rsipaMarc,
                List.of(marc)));
    }

    @Etantdonné("l'évaluation RSIPA {string} déjà versée")
    public void dejaVersee(String ligne) {
        dejaVersees.addAll(RapportRsipa.empreintes(lire(FormatDImportRsipa.gabaritDHypothese(), ENTETE, ligne)));
    }

    @Quand("on essaie le fichier RSIPA dont la ligne est {string}")
    public void essayer(String ligne) {
        rapport = rapport(ENTETE, ligne);
    }

    @Quand("on verse le fichier RSIPA aux lignes {string} et {string}, la ligne {int} tranchée pour {string}")
    public void verser(String premiere, String seconde, int tranchee, String prenom) {
        rapport = rapport(ENTETE, premiere, seconde);
        versees = rapport.aVerser(Map.of(tranchee, parPrenom.get(prenom).usager()));
    }

    @Quand("on verse le fichier RSIPA dont la ligne est {string}, tranchée pour un inconnu")
    public void verserPourUnInconnu(String ligne) {
        refus = refus(() -> rapport(ENTETE, ligne).aVerser(Map.of(2, new IdentifiantUsager(new UUID(557, 99)))));
    }

    @Quand("on essaie avec le gabarit un fichier RSIPA d'en-tête {string}")
    public void enteteEtranger(String entete) {
        refus = refus(() -> rapport(entete, "TREL48031201;2026-11-03;7"));
    }

    @Quand("on décrit un format RSIPA qui ne nomme que le nom, le jour et le profil")
    public void formatSansIdentifiant() {
        Map<ChampRsipa, String> colonnes = new EnumMap<>(ChampRsipa.class);
        colonnes.put(ChampRsipa.NOM, "NOM");
        colonnes.put(ChampRsipa.DATE_EVALUATION, "DATE");
        colonnes.put(ChampRsipa.PROFIL_ISO_SMAF, "PROFIL");
        refus = refus(() -> new FormatDImportRsipa(1, FormatDImportRsipa.gabaritDHypothese().structure(), colonnes,
                Optional.of(new FormatDImportRsipa.Declaration("essai", "pilote", Instant.EPOCH))));
    }

    @Alors("la ligne RSIPA {int} est {string}")
    public void issue(int numero, String nature) {
        assertThat(ligne(numero).issue().nature()).isEqualTo(IssueRsipa.Nature.valueOf(nature));
    }

    @Alors("la ligne RSIPA {int} est {string} pour {string}")
    public void issuePour(int numero, String nature, String prenom) {
        issue(numero, nature);
        assertThat(ligne(numero).issue().usager()).contains(parPrenom.get(prenom));
    }

    @Alors("la ligne RSIPA {int} est {string} pour le motif {string}")
    public void issueMotivee(int numero, String nature, String motif) {
        issue(numero, nature);
        assertThat(ligne(numero).issue().motif()).hasValueSatisfying(lu -> assertThat(lu.name()).isEqualTo(motif));
    }

    @Alors("la ligne RSIPA {int} est {string} pour le motif {string}, entre {string}")
    public void ambigue(int numero, String nature, String motif, String prenoms) {
        issueMotivee(numero, nature, motif);
        assertThat(ligne(numero).issue().candidats()).containsExactlyElementsOf(Arrays.stream(prenoms.split(", "))
                .map(parPrenom::get).toList());
    }

    @Alors("l'évaluation RSIPA de la ligne {int} porte le profil {int}, le score {string} et le jour {string}")
    public void contenu(int numero, int profil, String score, String jour) {
        EvaluationRsipaLue evaluation = ligne(numero).lue().evaluation().orElseThrow();
        assertThat(evaluation.contenu().profil().rang()).isEqualTo(profil);
        assertThat(evaluation.contenu().score().orElseThrow().valeur()).isEqualByComparingTo(score);
        assertThat(evaluation.contenu().evalueeLe()).isEqualTo(LocalDate.parse(jour));
    }

    @Alors("{int} évaluations RSIPA sont versées : la ligne {int} à {string} et la ligne {int} à {string}")
    public void versees(int nombre, int premiere, String premierPrenom, int seconde, String secondPrenom) {
        assertThat(versees).hasSize(nombre);
        assertThat(versees).extracting(RapportRsipa.AVerser::numero, RapportRsipa.AVerser::usager).containsExactly(
                org.assertj.core.groups.Tuple.tuple(premiere, parPrenom.get(premierPrenom).usager()),
                org.assertj.core.groups.Tuple.tuple(seconde, parPrenom.get(secondPrenom).usager()));
    }

    @Alors("l'import RSIPA est refusé : {string}")
    public void refuse(String message) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).isEqualTo(message);
    }

    private RapportRsipa rapport(String... lignes) {
        return RapportRsipa.etablir(lire(FormatDImportRsipa.gabaritDHypothese(), lignes), candidats, dejaVersees);
    }

    private static List<LigneRsipa> lire(FormatDImportRsipa format, String... lignes) {
        return LectureDuFichierRsipa.lire(new FichierRsipa("export-rsipa.csv",
                String.join("\n", lignes).getBytes(StandardCharsets.UTF_8)), format, AUJOURDHUI);
    }

    private RapportRsipa.Ligne ligne(int numero) {
        return rapport.lignes().stream().filter(ligne -> ligne.lue().numero() == numero).findFirst().orElseThrow();
    }

    private static RegleMetierViolee refus(Runnable geste) {
        try {
            geste.run();
            return null;
        } catch (RegleMetierViolee refusee) {
            return refusee;
        }
    }
}
