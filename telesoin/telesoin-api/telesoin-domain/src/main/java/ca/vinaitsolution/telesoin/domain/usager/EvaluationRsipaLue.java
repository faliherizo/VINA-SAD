package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Une évaluation lue d'une ligne d'un fichier du RSIPA (addenda 1, Q13; ADR-0177) : qui elle désigne, et ce qu'elle
 * apporte. Son {@linkplain #empreinte() empreinte} la reconnaît d'un import à l'autre.
 */
public record EvaluationRsipaLue(Identification identification, ContenuDEvaluationRsipa contenu) {

    /** Sépare les valeurs de l'empreinte : un caractère qu'aucune cellule admise ne porte. */
    private static final String SEPARATEUR = "\u001F";

    /**
     * Qui l'évaluation désigne : par son NAM, par l'identifiant que le système source lui donne, ou par les deux. Le
     * nom n'apparie jamais : il signale seulement une discordance avec la fiche.
     */
    public record Identification(Optional<NumeroAssuranceMaladie> nam, Optional<String> identifiantSource,
                                 Optional<String> nom) {

        public Identification {
            nam = nam == null ? Optional.empty() : nam;
            identifiantSource = identifiantSource == null ? Optional.empty() : identifiantSource;
            nom = nom == null ? Optional.empty() : nom;
            if (nam.isEmpty() && identifiantSource.isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.usager.evaluation-rsipa-identifiant-fiable",
                        "Une évaluation du RSIPA désigne son usager par son NAM ou son identifiant source.");
            }
        }
    }

    public EvaluationRsipaLue {
        if (identification == null || contenu == null) {
            throw new RegleMetierViolee("refus.domaine.usager.evaluation-rsipa-lue-complete",
                    "Une évaluation lue dit qui elle désigne et ce qu'elle apporte.");
        }
    }

    /**
     * L'empreinte de l'évaluation : son identification (sans le nom, qu'une correction ne doit pas changer) et tout son
     * contenu. Un second import du même export, ou d'un export qui la reprend, la reconnaît.
     */
    public String empreinte() {
        ContenuDEvaluationRsipa.Precisions precisions = contenu.precisions();
        String canonique = String.join(SEPARATEUR,
                identification.nam().map(NumeroAssuranceMaladie::valeur).orElse(""),
                identification.identifiantSource().orElse(""), contenu.evalueeLe().toString(),
                Integer.toString(contenu.profil().rang()),
                contenu.score().map(ScoreSmaf::valeur).map(BigDecimal::toPlainString).orElse(""),
                precisions.type().orElse(""), precisions.numero().orElse(""), precisions.sommaire().orElse(""));
        return EmpreinteRsipa.de(canonique.getBytes(StandardCharsets.UTF_8));
    }
}
