package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Le calendrier de conservation d'un établissement : toutes les versions de toutes ses règles, en
 * ajout seul (Devis 16.19, ADR-0036).
 *
 * <p>Il dit quelle règle s'applique à une catégorie un jour donné, et décide si une version nouvelle
 * est admissible : elle s'accorde à ce que la catégorie épure, et ne prend pas effet avant la
 * version qu'elle remplace.
 */
public final class CalendrierDeConservation {

    /** Contrat 10.12.01, Devis 16.14 : journaux conservés au moins douze mois suivant l'opération. */
    public static final int MOIS_MINIMUM_DU_JOURNAL = 12;

    private final List<RegleDeConservation> regles;

    public CalendrierDeConservation(List<RegleDeConservation> regles) {
        this.regles = List.copyOf(regles);
    }

    /** Les versions de la règle d'une catégorie, de la plus récente à la plus ancienne. */
    public List<RegleDeConservation> versions(IdentifiantValeur categorie) {
        return regles.stream().filter(regle -> regle.categorie().equals(categorie))
                .sorted(Comparator.comparingInt(RegleDeConservation::version).reversed()).toList();
    }

    /** La version en vigueur ce jour-là : la plus récente déjà entrée en vigueur. */
    public Optional<RegleDeConservation> enVigueur(IdentifiantValeur categorie, LocalDate jour) {
        return versions(categorie).stream().filter(regle -> !regle.termes().enVigueurLe().isAfter(jour)).findFirst();
    }

    /**
     * Établit la version suivante de la règle de cette catégorie.
     *
     * @throws RegleMetierViolee si la catégorie est retirée, si le point de départ ne se date pas pour
     *                           ce qu'elle épure, si le journal se conserverait moins de douze mois, si
     *                           elle archiverait autre chose qu'un dossier d'usager, ou si la version
     *                           prendrait effet avant celle qu'elle remplace
     */
    public RegleDeConservation consigner(CategorieDeConservation categorie, TermesDeLaRegle termes,
                                         Consignation consignation) {
        if (!categorie.estActive()) {
            throw new RegleMetierViolee("refus.domaine.conservation.categorie-retiree-usage-reactivez-avant-fixer-regle",
                    "La catégorie « {{categorie}} » est retirée de l'usage : réactivez-la avant d'en fixer la règle.",
                    ParametreDeRefus.texte("categorie", String.valueOf(categorie.libelle())));
        }
        categorie.objet().ifPresent(objet -> exigerCompatible(objet, termes));
        List<RegleDeConservation> precedentes = versions(categorie.id());
        precedentes.stream().findFirst().ifPresent(derniere -> {
            if (termes.enVigueurLe().isBefore(derniere.termes().enVigueurLe())) {
                throw new RegleMetierViolee("refus.domaine.conservation.version-vigueur-depuis-version-nouvelle-prend-effet",
                        "La version {{derniere}} est en vigueur depuis le {{derniere2}} : une version nouvelle ne prend pas effet avant elle.",
                        ParametreDeRefus.texte("derniere", String.valueOf(derniere.version())),
                        ParametreDeRefus.texte("derniere2", String.valueOf(derniere.termes().enVigueurLe())));
            }
        });
        return new RegleDeConservation(consignation, categorie.id(), precedentes.size() + 1, termes);
    }

    private static void exigerCompatible(ObjetConserve objet, TermesDeLaRegle termes) {
        if (!objet.pointsDeDepartAdmis().contains(termes.pointDeDepart())) {
            throw new RegleMetierViolee("refus.domaine.conservation.date",
                    "« {{termes}} » ne se date pas pour « {{objet}} ».",
                    ParametreDeRefus.texte("termes", String.valueOf(termes.pointDeDepart().libelle())),
                    ParametreDeRefus.texte("objet", String.valueOf(objet.libelle())));
        }
        DureeDeConservation duree = termes.duree();
        if (objet == ObjetConserve.JOURNAL_D_UTILISATION && duree.estEnMois()
                && duree.mois() < MOIS_MINIMUM_DU_JOURNAL) {
            throw new RegleMetierViolee("refus.domaine.conservation.journal-utilisation-conserve-moins-mois-suivant-operation",
                    "Le journal d'utilisation se conserve au moins {{moisMinimumDuJournal}} mois suivant l'opération (Contrat 10.12.01, Devis 16.14).",
                    ParametreDeRefus.texte("moisMinimumDuJournal", String.valueOf(MOIS_MINIMUM_DU_JOURNAL)));
        }
        if (termes.aLEcheance() == ActionALEcheance.ARCHIVER && objet != ObjetConserve.DOSSIER_DE_L_USAGER) {
            throw new RegleMetierViolee("refus.domaine.conservation.seul-dossier-usager-archive-echeance-adr-0092",
                    "Seul le dossier d'un usager s'archive à l'échéance (ADR-0092) : « {{objet}} » se détruit.",
                    ParametreDeRefus.texte("objet", String.valueOf(objet.libelle())));
        }
    }
}
