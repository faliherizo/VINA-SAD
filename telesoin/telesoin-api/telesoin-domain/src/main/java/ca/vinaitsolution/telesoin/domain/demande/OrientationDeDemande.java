package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Orientation d'une demande vers un destinataire, et son suivi (critère 2.4 du Devis, ADR-0029).
 *
 * <p>Proposée par l'équipe qui porte la demande, elle reçoit <strong>une seule réponse</strong> :
 * acceptée ou refusée par le destinataire, ou retirée par l'émetteur. Le refus et le retrait sont
 * motivés. Les commentaires échangés entre-temps sont des lignes à part, en ajout seul.
 *
 * @param emettrice l'équipe qui portait la demande à l'orientation
 * @param motif     pourquoi la demande est orientée
 */
public record OrientationDeDemande(UUID identifiant, UUID demande, IdentifiantEtablissement etablissement,
                                   IdentifiantUsager usager, IdentifiantEquipe emettrice, Destinataire destinataire,
                                   String motif, Proposition proposition, Reponse reponse) {

    static final int MOTIF_MAXIMAL = 1000;

    /** Qui a proposé l'orientation, et quand. */
    public record Proposition(String par, Instant le) {

        public Proposition {
            if (par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.demande.orientation-imputable-datee",
                        "Une orientation est imputable et datée.");
            }
        }
    }

    /** La réponse unique : son statut, qui l'a donnée, quand, et pourquoi pour un refus ou un retrait. */
    public record Reponse(StatutDOrientation statut, String par, Instant le, String motif) {

        public Reponse {
            Objects.requireNonNull(statut, "statut");
            motif = motif == null || motif.isBlank() ? null : motif.strip();
            if (statut == StatutDOrientation.PROPOSEE || par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.demande.reponse-dit-repondu-quand-ete-decide",
                        "Une réponse dit qui a répondu, quand, et ce qui a été décidé.");
            }
            if (motif == null && statut != StatutDOrientation.ACCEPTEE) {
                throw new RegleMetierViolee("refus.domaine.demande.refus-retrait-orientation-exige-motif",
                        "Un refus ou un retrait d'orientation exige un motif.");
            }
            if (motif != null && motif.length() > EvenementDeDemande.MOTIF_MAXIMAL) {
                throw new RegleMetierViolee("refus.domaine.demande.motif-tient-caracteres",
                        "Un motif tient en {{motifMaximal}} caractères.",
                        ParametreDeRefus.texte("motifMaximal", String.valueOf(EvenementDeDemande.MOTIF_MAXIMAL)));
            }
        }
    }

    public OrientationDeDemande {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(demande, "demande");
        Objects.requireNonNull(proposition, "proposition");
        if (etablissement == null || usager == null || emettrice == null || destinataire == null) {
            throw new RegleMetierViolee("refus.domaine.demande.orientation-nomme-sa-demande-son-equipe",
                    "Une orientation nomme sa demande, son équipe émettrice et son destinataire.");
        }
        if (destinataire.equals(new Destinataire.Equipe(emettrice))) {
            throw new RegleMetierViolee("refus.domaine.demande.demande-releve-deja-equipe-rien-oriente",
                    "La demande relève déjà de cette équipe : rien n'est orienté.");
        }
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.demande.orientation-dit-pourquoi-demande-orientee",
                    "Une orientation dit pourquoi la demande est orientée.");
        }
        motif = motif.strip();
        if (motif.length() > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.demande.motif-orientation-tient-caracteres",
                    "Le motif d'une orientation tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
        }
    }

    /** Oriente la demande telle qu'elle est : son équipe en est l'émettrice. */
    public static OrientationDeDemande proposer(UUID identifiant, DemandeDeService demande, Destinataire destinataire,
                                                String motif, Proposition proposition) {
        if (demande.nature().estClose()) {
            throw new RegleMetierViolee("refus.domaine.demande.demande-close-oriente-plus",
                    "Une demande close ne s'oriente plus.");
        }
        return new OrientationDeDemande(identifiant, demande.identifiant(), demande.etablissement(), demande.usager(),
                demande.equipe(), destinataire, motif, proposition, null);
    }

    public StatutDOrientation statut() {
        return reponse == null ? StatutDOrientation.PROPOSEE : reponse.statut();
    }

    public Optional<Reponse> reponseDonnee() {
        return Optional.ofNullable(reponse);
    }

    public boolean estEnAttenteDeReponse() {
        return reponse == null;
    }

    /** Inscrit la réponse unique; une orientation déjà répondue ne se répond plus. */
    public OrientationDeDemande repondre(Reponse laReponse) {
        Objects.requireNonNull(laReponse, "reponse");
        if (!estEnAttenteDeReponse()) {
            throw new RegleMetierViolee("refus.domaine.demande.orientation-deja-recu-reponse",
                    "Cette orientation a déjà reçu sa réponse : « {{libelle}} ».",
                    ParametreDeRefus.texte("libelle", String.valueOf(statut().libelle())));
        }
        return new OrientationDeDemande(identifiant, demande, etablissement, usager, emettrice, destinataire, motif,
                proposition, laReponse);
    }
}
