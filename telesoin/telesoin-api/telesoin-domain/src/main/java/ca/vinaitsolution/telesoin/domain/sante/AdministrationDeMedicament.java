package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * L'administration d'un médicament du profil, consignée au dossier (addenda 1, Q40; critère 4.1; ADR-0176) : prévue,
 * donnée ou non donnée, avec la dose, la voie, l'heure et l'intervenant qui la consigne.
 *
 * <p>C'est la documentation d'un <strong>acte délégué</strong> lié à l'administration — non le circuit du médicament :
 * rien ici ne valide une ordonnance, ne prépare ni ne distribue un médicament (Q40 les exclut). L'objet n'a d'ailleurs
 * aucun champ pour le faire.
 *
 * <p>En ajout seul : une administration ne se réécrit pas. Une administration <em>réalise</em> la prise prévue qu'elle
 * documente; une erreur se corrige par un {@link AddendumDeCorrection} qui la remplace sans l'effacer (voir
 * {@link HistoriqueDesAdministrations}).
 *
 * @param realise  la prise prévue que cette administration documente, s'il y en a une
 * @param addendum la correction qu'elle apporte à une administration antérieure, s'il y a lieu
 */
public record AdministrationDeMedicament(UUID identifiant, Visee visee, Geste geste, Consignation consignation,
                                         Optional<UUID> realise, Optional<AddendumDeCorrection> addendum) {

    static final int DOSE_MAXIMALE = 120;
    static final int MOTIF_MAXIMAL = 500;
    static final int AUTEUR_MAXIMAL = 128;

    /**
     * À qui, et quel médicament du profil.
     *
     * @param medicament la ligne du profil médicamenteux administrée
     */
    public record Visee(IdentifiantUsager usager, IdentifiantEtablissement etablissement, UUID medicament) {

        public Visee {
            if (usager == null || etablissement == null || medicament == null) {
                throw new RegleMetierViolee("refus.domaine.sante.administration-nomme-usager-et-medicament",
                        "Une administration nomme son usager, son établissement et le médicament du profil.");
            }
        }
    }

    /**
     * Ce qui a été fait, ou devait l'être.
     *
     * @param prevueA      l'heure prévue — exigée d'une prise prévue, facultative sinon
     * @param administreeA l'heure de l'administration — exigée d'une prise donnée, refusée sinon
     * @param dose         la dose, en clair — exigée d'une prise prévue ou donnée
     * @param voie         la voie d'administration (référentiel {@code voie-d-administration})
     * @param motif        pourquoi le médicament n'a pas été donné — exigé d'une prise non donnée, refusé sinon
     */
    public record Geste(IssueDAdministration issue, Optional<Instant> prevueA, Optional<Instant> administreeA,
                        Optional<String> dose, IdentifiantValeur voie, Optional<String> motif) {

        public Geste {
            if (issue == null || voie == null) {
                throw new RegleMetierViolee("refus.domaine.sante.administration-dit-son-issue-et-sa-voie",
                        "Une administration dit si elle est prévue, donnée ou non donnée, et par quelle voie.");
            }
            prevueA = prevueA == null ? Optional.empty() : prevueA;
            administreeA = administreeA == null ? Optional.empty() : administreeA;
            dose = Textes.nettoye(dose);
            motif = Textes.nettoye(motif);
            if (dose.filter(texte -> texte.length() > DOSE_MAXIMALE).isPresent()) {
                throw new RegleMetierViolee("refus.domaine.sante.dose-administree-trop-longue",
                        "La dose tient en 120 caractères.");
            }
            if (motif.filter(texte -> texte.length() > MOTIF_MAXIMAL).isPresent()) {
                throw new RegleMetierViolee("refus.domaine.sante.motif-de-non-administration-trop-long",
                        "Le motif de non-administration tient en 500 caractères.");
            }
            exigerSelonLIssue(issue, new Saisie(prevueA, administreeA, dose, motif));
        }

        private record Saisie(Optional<Instant> prevueA, Optional<Instant> administreeA, Optional<String> dose,
                              Optional<String> motif) {
        }

        private static void exigerSelonLIssue(IssueDAdministration issue, Saisie saisie) {
            if (issue == IssueDAdministration.PREVUE) {
                exigerUnePrevision(saisie);
            } else if (issue == IssueDAdministration.DONNEE) {
                exigerUnDon(saisie);
            } else {
                exigerUnMotif(saisie);
            }
        }

        private static void exigerUnePrevision(Saisie saisie) {
            if (saisie.prevueA().isEmpty() || saisie.dose().isEmpty() || saisie.administreeA().isPresent()
                    || saisie.motif().isPresent()) {
                throw new RegleMetierViolee("refus.domaine.sante.prise-prevue-dit-quand-et-combien",
                        "Une prise prévue dit à quelle heure et quelle dose; elle n'a ni heure d'administration ni "
                                + "motif.");
            }
        }

        private static void exigerUnDon(Saisie saisie) {
            if (saisie.administreeA().isEmpty() || saisie.dose().isEmpty() || saisie.motif().isPresent()) {
                throw new RegleMetierViolee("refus.domaine.sante.prise-donnee-dit-quand-et-combien",
                        "Une prise donnée dit à quelle heure et quelle dose ont été administrées.");
            }
        }

        private static void exigerUnMotif(Saisie saisie) {
            if (saisie.motif().isEmpty() || saisie.administreeA().isPresent()) {
                throw new RegleMetierViolee("refus.domaine.sante.prise-non-donnee-dit-pourquoi",
                        "Une prise non donnée dit pourquoi; elle n'a pas d'heure d'administration.");
            }
        }
    }

    /**
     * Qui a consigné l'administration, et quand. Pour un acte, c'est l'intervenant qui l'a accompli : on ne consigne
     * pas au nom d'un autre.
     */
    public record Consignation(String par, Instant le) {

        public Consignation {
            if (par == null || par.isBlank() || par.length() > AUTEUR_MAXIMAL || le == null) {
                throw new RegleMetierViolee("refus.domaine.sante.administration-imputable",
                        "Une administration nomme l'intervenant qui la consigne, et quand.");
            }
        }
    }

    public AdministrationDeMedicament {
        if (identifiant == null || visee == null || geste == null || consignation == null) {
            throw new RegleMetierViolee("refus.domaine.sante.administration-nomme-usager-et-medicament",
                    "Une administration nomme son usager, son établissement et le médicament du profil.");
        }
        realise = realise == null ? Optional.empty() : realise;
        addendum = addendum == null ? Optional.empty() : addendum;
        if (realise.isPresent() && !geste.issue().estUnActe()) {
            throw new RegleMetierViolee("refus.domaine.sante.prevision-ne-realise-aucune-prise",
                    "Une prise prévue ne réalise aucune autre prise : seule une prise donnée ou non donnée le fait.");
        }
        if (realise.filter(identifiant::equals).isPresent()
                || addendum.map(AddendumDeCorrection::corrige).filter(identifiant::equals).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.sante.administration-ne-se-vise-pas-elle-meme",
                    "Une administration ne se réalise ni ne se corrige elle-même.");
        }
        if (geste.administreeA().filter(heure -> heure.isAfter(consignation.le())).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.sante.administration-pas-dans-le-futur",
                    "On ne consigne pas une administration avant de l'avoir faite.");
        }
    }

    /**
     * Vérifie que cette administration peut documenter la prise prévue : la même ligne du profil.
     *
     * @throws RegleMetierViolee sinon
     */
    public void exigerQuElleRealise(AdministrationDeMedicament prevue) {
        if (!realise.equals(Optional.of(prevue.identifiant())) || !visee.equals(prevue.visee())) {
            throw new RegleMetierViolee("refus.domaine.sante.prise-realisee-du-meme-medicament",
                    "Une administration documente une prise prévue du même médicament.");
        }
    }

    /**
     * Vérifie que cet addendum peut corriger l'administration : la même ligne du profil, la même nature — une
     * prévision corrige une prévision, un acte corrige un acte —, sans documenter une autre prise.
     *
     * @throws RegleMetierViolee sinon
     */
    public void exigerQuIlCorrige(AdministrationDeMedicament corrigee) {
        boolean memeCible = addendum.map(AddendumDeCorrection::corrige).equals(Optional.of(corrigee.identifiant()))
                && visee.equals(corrigee.visee());
        if (!memeCible || realise.isPresent()
                || geste.issue().estUnActe() != corrigee.geste().issue().estUnActe()) {
            throw new RegleMetierViolee("refus.domaine.sante.addendum-garde-la-nature-de-l-administration",
                    "Un addendum corrige le même médicament et garde sa nature : une prise prévue par une prise "
                            + "prévue, un acte par un acte.");
        }
    }

    /** L'heure qui situe l'administration : celle du geste, à défaut l'heure prévue, à défaut la consignation. */
    public Instant moment() {
        return geste.administreeA().or(geste::prevueA).orElse(consignation.le());
    }
}
