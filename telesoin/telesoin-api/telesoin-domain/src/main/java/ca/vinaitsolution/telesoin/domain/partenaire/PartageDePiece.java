package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Une pièce jointe du dossier ouverte à un partenaire, sur un mandat (critères 8.2 et 8.4, ADR-0080). Rien n'est
 * partagé par défaut : chaque pièce l'est par un geste de l'équipe qui suit le mandat, et le partage se retire. Le
 * partenaire ne la lit que tant que le mandat est en cours et que l'usager admet le partage avec les partenaires.
 */
public record PartageDePiece(UUID identifiant, IdentifiantEtablissement etablissement, UUID mandat, UUID partenaire,
                             IdentifiantUsager usager, UUID piece, String par, Instant le, Optional<Retrait> retrait) {

    static final int MOTIF_MAXIMAL = 500;

    /** Le retrait du partage : qui, quand, pourquoi. */
    public record Retrait(String par, Instant le, String motif) {

        public Retrait {
            if (par == null || par.isBlank() || le == null || motif == null || motif.isBlank()
                    || motif.length() > MOTIF_MAXIMAL) {
                throw new RegleMetierViolee("refus.domaine.partenaire.retirer-partage-dit-qui-quand-pourquoi-caracteres",
                        "Retirer un partage dit qui, quand et pourquoi ({{motifMaximal}} caractères au plus).",
                        ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
            }
            motif = motif.strip();
        }
    }

    public PartageDePiece {
        if (identifiant == null || etablissement == null || mandat == null || partenaire == null || usager == null
                || piece == null || par == null || par.isBlank() || le == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.partage-nomme-son-mandat-son-partenaire-usager",
                    "Un partage nomme son mandat, son partenaire, l'usager, la pièce, son auteur "
                    + "et sa date.");
        }
        retrait = retrait == null ? Optional.empty() : retrait;
    }

    public boolean estActif() {
        return retrait.isEmpty();
    }

    /** Le même partage, retiré; une seule fois. */
    public PartageDePiece retirer(Retrait leRetrait) {
        if (!estActif()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.partage-deja-retire", "Ce partage est déjà retiré.");
        }
        return new PartageDePiece(identifiant, etablissement, mandat, partenaire, usager, piece, par, le,
                Optional.of(leRetrait));
    }

    /** Vrai si le partenaire peut lire la pièce : partage actif, mandat en cours et usager qui admet le partage. */
    public boolean lisiblePar(Mandat leMandat, boolean usagerAdmetLePartage) {
        return estActif() && leMandat.identifiant().equals(mandat) && leMandat.partenaire().equals(partenaire)
                && leMandat.estEnCours() && usagerAdmetLePartage;
    }
}
