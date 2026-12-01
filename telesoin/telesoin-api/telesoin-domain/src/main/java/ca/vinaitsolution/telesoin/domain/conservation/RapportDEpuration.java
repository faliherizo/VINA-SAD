package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Rapport d'exécution d'une épuration approuvée (Devis 16.19 : « avec rapports d'exécution »),
 * conservé en ajout seul : élément par élément, ce qui a été détruit, épargné ou a échoué, et pourquoi.
 *
 * <p>La destruction d'un dossier y renvoie à son instruction, dont le journal d'effacement (conservé
 * 3 ans, annexe 10.23.06 A) détaille les tables, les lignes et les empreintes; l'archivage d'un dossier, à son
 * paquet scellé et à l'empreinte de celui-ci (ADR-0092).
 */
public record RapportDEpuration(UUID proposition, IdentifiantEtablissement etablissement, String executeePar,
                                Instant debut, Instant fin, List<Resultat> resultats) {

    /**
     * @param rang        rang de l'élément de la proposition
     * @param instruction instruction de destruction inscrite au registre, pour un dossier détruit
     * @param volume      lignes ou entrées effacées, quand l'élément a été détruit
     * @param effaces     les éléments effacés un à un — les pièces jointes, par leur identifiant (ADR-0091)
     * @param paquet      le paquet d'archive scellé, pour un dossier archivé (ADR-0092)
     */
    public record Resultat(int rang, IssueDeLEpuration issue, String detail, Optional<UUID> instruction,
                           Optional<Long> volume, List<UUID> effaces, Optional<PaquetScelle> paquet) {

        public Resultat {
            if (issue == null || detail == null || detail.isBlank() || instruction == null || volume == null
                    || effaces == null || paquet == null) {
                throw new RegleMetierViolee("refus.domaine.conservation.chaque-resultat-epuration-dit-issue-pourquoi",
                        "Chaque résultat d'épuration dit son issue et pourquoi.");
            }
            if (issue != IssueDeLEpuration.DETRUIT && !effaces.isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.conservation.seul-element-detruit-nomme-qui-ete-efface",
                        "Seul un élément détruit nomme ce qui a été effacé.");
            }
            if ((issue == IssueDeLEpuration.ARCHIVE) != paquet.isPresent()) {
                throw new RegleMetierViolee("refus.domaine.conservation.dossier-archive-lui-seul-nomme-paquet-archive",
                        "Un dossier archivé, et lui seul, nomme son paquet d'archive.");
            }
            effaces = List.copyOf(effaces);
        }

        /** Un résultat sans paquet d'archive. */
        public Resultat(int rang, IssueDeLEpuration issue, String detail, Optional<UUID> instruction,
                        Optional<Long> volume, List<UUID> effaces) {
            this(rang, issue, detail, instruction, volume, effaces, Optional.empty());
        }

        /** Un résultat qui ne nomme pas d'élément effacé un à un. */
        public Resultat(int rang, IssueDeLEpuration issue, String detail, Optional<UUID> instruction,
                        Optional<Long> volume) {
            this(rang, issue, detail, instruction, volume, List.of());
        }

        public static Resultat detruit(int rang, String detail, Optional<UUID> instruction, long volume) {
            return new Resultat(rang, IssueDeLEpuration.DETRUIT, detail, instruction, Optional.of(volume));
        }

        /** Des pièces jointes effacées par la destruction ciblée, nommées une à une au rapport. */
        public static Resultat piecesEffacees(int rang, String detail, UUID instruction, long volume,
                                              List<UUID> pieces) {
            return new Resultat(rang, IssueDeLEpuration.DETRUIT, detail, Optional.of(instruction), Optional.of(volume),
                    pieces);
        }

        /** Un dossier scellé dans son paquet d'archive et passé en lecture seule (ADR-0092). */
        public static Resultat archive(int rang, String detail, PaquetScelle paquet) {
            return new Resultat(rang, IssueDeLEpuration.ARCHIVE, detail, Optional.empty(), Optional.empty(), List.of(),
                    Optional.of(paquet));
        }

        public static Resultat epargne(int rang, String detail) {
            return new Resultat(rang, IssueDeLEpuration.EPARGNE, detail, Optional.empty(), Optional.empty());
        }

        public static Resultat echec(int rang, String detail) {
            return new Resultat(rang, IssueDeLEpuration.ECHEC, detail, Optional.empty(), Optional.empty());
        }
    }

    public RapportDEpuration {
        if (proposition == null || etablissement == null || executeePar == null || debut == null || fin == null
                || resultats == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.rapport-epuration-dit-quelle-proposition-qui-quand",
                    "Un rapport d'épuration dit quelle proposition, par qui, quand et avec quels "
                    + "résultats.");
        }
        if (fin.isBefore(debut)) {
            throw new RegleMetierViolee("refus.domaine.conservation.epuration-finit-avant-avoir-commence",
                    "Une épuration ne finit pas avant d'avoir commencé.");
        }
        resultats = List.copyOf(resultats);
    }

    public long compter(IssueDeLEpuration issue) {
        return resultats.stream().filter(resultat -> resultat.issue() == issue).count();
    }
}
