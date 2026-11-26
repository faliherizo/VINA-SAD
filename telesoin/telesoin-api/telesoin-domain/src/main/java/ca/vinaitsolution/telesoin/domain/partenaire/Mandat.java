package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Mandat confié à un partenaire (critères 2.4, 8.2 et 8.3 du Devis, ADR-0047) : il naît de l'acceptation,
 * par le partenaire, d'une orientation de demande, sous une entente qui couvre le service. C'est le
 * <strong>titre d'accès</strong> du partenaire : il ne voit, n'échange et ne confirme que sur les usagers et
 * les demandes de ses mandats en cours, et seulement tant que l'usager admet le partage avec les partenaires.
 *
 * <p>L'équipe qui portait la demande garde la demande et suit le mandat. Le mandat prend fin une fois,
 * motivé, par cette équipe.
 *
 * @param equipe l'équipe émettrice de l'orientation, qui suit le mandat (portée d'équipe)
 * @param service le service demandé, couvert par l'entente
 */
public record Mandat(UUID identifiant, IdentifiantEtablissement etablissement, UUID partenaire, UUID entente,
                    UUID orientation, UUID demande, IdentifiantUsager usager, IdentifiantEquipe equipe,
                    IdentifiantValeur service, String acceptePar, Instant confieLe, Optional<Fin> fin) {

    static final int MOTIF_MAXIMAL = 500;

    /** La fin du mandat : qui y a mis fin, quand, pourquoi. */
    public record Fin(String par, Instant le, String motif) {

        public Fin {
            motif = Coordonnees.nettoyer(motif, MOTIF_MAXIMAL, "Le motif de la fin du mandat");
            if (par == null || par.isBlank() || le == null || motif == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.fin-mandat-dit-mis-fin-quand-pourquoi",
                        "La fin d'un mandat dit qui y a mis fin, quand et pourquoi.");
            }
        }
    }

    public Mandat {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(etablissement, "etablissement");
        fin = fin == null ? Optional.empty() : fin;
        if (partenaire == null || entente == null || orientation == null || demande == null || usager == null
                || equipe == null || service == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.mandat-nomme-son-partenaire-son-entente",
                    "Un mandat nomme son partenaire, son entente, l'orientation acceptée, la "
                    + "demande, l'usager, l'équipe qui le suit et le service confié.");
        }
        if (acceptePar == null || acceptePar.isBlank() || confieLe == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.mandat-dit-accepte-quand",
                    "Un mandat dit qui l'a accepté et quand.");
        }
        if (fin.filter(laFin -> laFin.le().isBefore(confieLe)).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.mandat-prend-fin-avant-avoir-ete-confie",
                    "Un mandat ne prend pas fin avant d'avoir été confié.");
        }
    }

    public boolean estEnCours() {
        return fin.isEmpty();
    }

    /** Vrai si le mandat était en cours à cet instant : confié, et pas encore terminé. */
    public boolean estEnCoursA(Instant instant) {
        return !instant.isBefore(confieLe) && fin.filter(laFin -> !instant.isBefore(laFin.le())).isEmpty();
    }

    /** Met fin au mandat, une fois. */
    public Mandat terminer(Fin laFin) {
        Objects.requireNonNull(laFin, "fin");
        if (!estEnCours()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.mandat-deja-pris-fin", "Ce mandat a déjà pris fin.");
        }
        return new Mandat(identifiant, etablissement, partenaire, entente, orientation, demande, usager, equipe,
                service, acceptePar, confieLe, Optional.of(laFin));
    }

    /** On n'écrit et ne signale que sur un mandat en cours. */
    public void exigerEnCours() {
        if (!estEnCours()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.mandat-pris-fin-echange-plus-rien",
                    "Ce mandat a pris fin : il ne s'y échange plus rien.");
        }
    }
}
