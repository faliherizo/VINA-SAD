package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Un partenaire ou prestataire au répertoire de l'établissement (critères 8.1 et 8.3 du Devis, ADR-0047) :
 * EÉSAD, RPA, RI, RTF, organisme ou autre fournisseur autorisé, selon son type. Sa fiche se tient en
 * <strong>versions en ajout seul</strong> : modifier le partenaire, le suspendre ou le réactiver, c'est
 * inscrire une version de plus, imputée et datée, et l'historique dit ce qu'il était à chaque moment.
 */
public final class Partenaire {

    /** Une version de la fiche : son rang, son contenu, qui l'a inscrite et quand. */
    public record Version(int numero, FicheDuPartenaire fiche, String auteur, Instant inscriteLe) {

        public Version {
            Objects.requireNonNull(fiche, "fiche");
            if (numero < 1 || auteur == null || auteur.isBlank() || inscriteLe == null) {
                throw new RegleMetierViolee("refus.domaine.partenaire.version-partenaire-numerotee-imputable-datee",
                        "Une version de partenaire est numérotée, imputable et datée.");
            }
        }
    }

    private final UUID identifiant;
    private final IdentifiantEtablissement etablissement;
    private final List<Version> versions;

    /** Reconstitue un partenaire et ses versions, dans l'ordre de leur numéro. */
    public Partenaire(UUID identifiant, IdentifiantEtablissement etablissement, List<Version> versions) {
        this.identifiant = Objects.requireNonNull(identifiant, "identifiant");
        this.etablissement = Objects.requireNonNull(etablissement, "etablissement");
        if (versions == null || versions.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.partenaire-moins-sa-version-inscription",
                    "Un partenaire a au moins sa version d'inscription.");
        }
        this.versions = new ArrayList<>(versions.stream().sorted(Comparator.comparingInt(Version::numero)).toList());
        for (int rang = 0; rang < this.versions.size(); rang++) {
            if (this.versions.get(rang).numero() != rang + 1) {
                throw new RegleMetierViolee("refus.domaine.partenaire.versions-partenaire-suivent-sans-trou-partir-1",
                        "Les versions d'un partenaire se suivent sans trou, à partir de 1.");
            }
        }
    }

    /** Inscrit un partenaire au répertoire : sa première version. */
    public static Partenaire inscrire(UUID identifiant, IdentifiantEtablissement etablissement,
                                      FicheDuPartenaire fiche, String auteur, Instant le) {
        return new Partenaire(identifiant, etablissement, List.of(new Version(1, fiche, auteur, le)));
    }

    /**
     * Inscrit une nouvelle version de la fiche. Une fiche identique à l'actuelle n'en fait pas une : il n'y a
     * rien à tracer.
     */
    public Version modifier(FicheDuPartenaire fiche, String auteur, Instant le) {
        Objects.requireNonNull(fiche, "fiche");
        if (fiche.equals(fiche())) {
            throw new RegleMetierViolee("refus.domaine.partenaire.rien-change-fiche-partenaire",
                    "Rien n'a changé dans la fiche du partenaire.");
        }
        Version version = new Version(versions.size() + 1, fiche, auteur, le);
        versions.add(version);
        return version;
    }

    public UUID identifiant() {
        return identifiant;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public List<Version> versions() {
        return List.copyOf(versions);
    }

    public Version actuelle() {
        return versions.getLast();
    }

    public FicheDuPartenaire fiche() {
        return actuelle().fiche();
    }

    public boolean estActif() {
        return fiche().estActif();
    }
}
