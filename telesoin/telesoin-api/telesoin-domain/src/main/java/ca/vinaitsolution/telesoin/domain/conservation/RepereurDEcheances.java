package ca.vinaitsolution.telesoin.domain.conservation;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Repère ce qui est échu au calendrier de conservation et que rien ne retient (Devis 16.19, ADR-0036).
 *
 * <p>Prudence d'abord : une seule catégorie visant un objet sans durée en mois — à fixer ou
 * permanente — et rien de cet objet n'est proposé; un gel actif sur une catégorie suspend tout son
 * objet. Le dossier d'un usager n'est échu que lorsque <strong>toutes</strong> les règles qui le visent
 * le sont : la plus longue l'emporte. Le journal ne s'épure que par le début de sa chaîne (ADR-0013) :
 * le gel d'un usager arrête l'épuration à la première entrée qui le désigne — retirer celles qui suivent romprait la
 * chaîne —, et un gel de catégorie, qui ne désigne aucune entrée, la suspend en entier (ADR-0115).
 *
 * <p>Une seule des règles du dossier dit « archiver » (ADR-0092) et le dossier échu s'archive plutôt que de se
 * détruire : prudence encore, l'archivage conserve ce que la destruction efface. Un dossier déjà archivé n'est pas
 * proposé à nouveau; il ne l'est à la destruction que si toutes ses règles en vigueur disent « détruire ».
 *
 * <p>Les pièces jointes (ADR-0091) se repèrent par catégorie documentaire : les catégories de conservation qui
 * désignent la même catégorie de pièce s'appliquent ensemble, la plus longue l'emporte, et une seule à fixer ou
 * permanente retient toutes ces pièces. Le gel d'un usager retient ses pièces comme son dossier.
 *
 * <p>La règle fixée d'une catégorie documentaire l'emporte sur celle du dossier (critère 3.7, ADR-0138) : un dossier
 * échu dont une pièce est encore conservée par sa catégorie — ou dont la catégorie est permanente ou gelée — n'est
 * pas proposé à la destruction; il le sera quand ses pièces auront été épurées ou seront échues.
 */
public final class RepereurDEcheances {

    private RepereurDEcheances() {
    }

    public static Reperage reperer(SituationDeLaConservation situation) {
        List<String> raisons = new ArrayList<>();
        List<ElementDEpuration> dossiers = dossiers(situation, raisons);
        Optional<Reperage.SeuilDuJournal> journal = journal(situation, raisons);
        List<ElementDEpuration> pieces = PiecesEchues.reperer(situation, raisons);
        return new Reperage(dossiers, journal, pieces, raisons);
    }

    private static List<ElementDEpuration> dossiers(SituationDeLaConservation situation, List<String> raisons) {
        Optional<List<RegleDeConservation>> regles = reglesEnMois(situation, ObjetConserve.DOSSIER_DE_L_USAGER,
                raisons);
        if (regles.isEmpty()) {
            return List.of();
        }
        String fondement = fondement(regles.get());
        boolean archiver = regles.get().stream().anyMatch(RegleDeConservation::archive);
        PiecesQuiRetiennentLeDossier pieces = PiecesQuiRetiennentLeDossier.de(situation);
        Retenus retenus = new Retenus();
        List<ElementDEpuration> echus = new ArrayList<>();
        for (FaitsDeLUsager faits : situation.usagers()) {
            echeance(faits, regles.get(), situation).filter(situation.jour()::isAfter)
                    .filter(echeance -> retenus.admet(faits.usager(), situation, archiver, pieces))
                    .ifPresent(echeance -> echus.add(archiver
                            ? ElementDEpuration.archivage(faits.usager(), echeance, fondement)
                            : ElementDEpuration.dossier(faits.usager(), echeance, fondement)));
        }
        retenus.dire(raisons);
        return echus;
    }

    /** Les dossiers échus que quelque chose retient : un gel, un archivage déjà fait, leurs pièces jointes. */
    private static final class Retenus {

        private int geles;
        private int dejaArchives;
        private int parLesPieces;
        private final Set<String> categoriesQuiRetiennent = new TreeSet<>();

        boolean admet(UUID usager, SituationDeLaConservation situation, boolean archiver,
                      PiecesQuiRetiennentLeDossier pieces) {
            if (situation.gels().stream().anyMatch(gel -> gel.suspendLUsager(usager))) {
                geles++;
                return false;
            }
            if (archiver) {
                boolean archive = situation.archives().contains(usager);
                dejaArchives += archive ? 1 : 0;
                return !archive;
            }
            Set<String> retenantes = pieces.retiennent(usager);
            categoriesQuiRetiennent.addAll(retenantes);
            parLesPieces += retenantes.isEmpty() ? 0 : 1;
            return retenantes.isEmpty();
        }

        void dire(List<String> raisons) {
            if (geles > 0) {
                raisons.add("%d dossier(s) échu(s) retenu(s) par un gel.".formatted(geles));
            }
            if (dejaArchives > 0) {
                raisons.add("%d dossier(s) échu(s) déjà archivé(s) : en conservation semi-active."
                        .formatted(dejaArchives));
            }
            if (parLesPieces > 0) {
                raisons.add(("%d dossier(s) échu(s) retenu(s) par leurs pièces jointes (catégorie(s) %s) : la règle "
                        + "de la catégorie l'emporte sur celle du dossier.").formatted(parLesPieces,
                        categoriesQuiRetiennent.stream().map("« %s »"::formatted).collect(Collectors.joining(", "))));
            }
        }
    }

    /** La plus tardive des échéances de l'usager, ou rien si l'une d'elles ne court pas encore. */
    private static Optional<LocalDate> echeance(FaitsDeLUsager faits, List<RegleDeConservation> regles,
                                                SituationDeLaConservation situation) {
        LocalDate plusTardive = LocalDate.MIN;
        for (RegleDeConservation regle : regles) {
            Optional<LocalDate> echeance = faits.depart(regle.termes().pointDeDepart(), situation.zone())
                    .flatMap(regle.termes().duree()::echeance);
            if (echeance.isEmpty()) {
                return Optional.empty();
            }
            plusTardive = echeance.get().isAfter(plusTardive) ? echeance.get() : plusTardive;
        }
        return Optional.of(plusTardive);
    }

    private static Optional<Reperage.SeuilDuJournal> journal(SituationDeLaConservation situation,
                                                             List<String> raisons) {
        Optional<List<RegleDeConservation>> regles = reglesEnMois(situation, ObjetConserve.JOURNAL_D_UTILISATION,
                raisons);
        if (regles.isEmpty()) {
            return Optional.empty();
        }
        if (situation.gels().stream().anyMatch(gel -> gel.estActif() && gel.categorie().isPresent())) {
            raisons.add("Un gel de catégorie est actif : aucune entrée du journal ne s'y rattache par sa catégorie, "
                    + "l'épuration du journal d'utilisation est donc suspendue en entier.");
            return Optional.empty();
        }
        Set<UUID> geles = situation.gels().stream().filter(GelDeConservation::estActif)
                .flatMap(gel -> gel.usager().stream()).collect(Collectors.toSet());
        if (!geles.isEmpty()) {
            raisons.add("%d usager(s) gelé(s) : le journal d'utilisation ne s'épure que jusqu'à la première entrée qui "
                    .formatted(geles.size()) + "les désigne, sa chaîne ne s'épurant que par le début.");
        }
        int mois = regles.get().stream().mapToInt(regle -> regle.termes().duree().mois()).max().orElseThrow();
        return Optional.of(new Reperage.SeuilDuJournal(situation.jour().minusMonths(mois), fondement(regles.get()),
                geles));
    }

    /**
     * Les règles en vigueur des catégories actives qui visent cet objet, si toutes ont une durée en
     * mois et qu'aucune n'est gelée; rien sinon, la raison étant consignée.
     */
    private static Optional<List<RegleDeConservation>> reglesEnMois(SituationDeLaConservation situation,
                                                                    ObjetConserve objet, List<String> raisons) {
        List<CategorieDeConservation> visees = situation.categories().stream()
                .filter(categorie -> categorie.gouverne(objet)).toList();
        if (visees.isEmpty()) {
            raisons.add("Aucune catégorie active ne vise « %s » : rien n'en est épuré.".formatted(objet.libelle()));
            return Optional.empty();
        }
        return reglesEnMois(situation, visees, raisons);
    }

    /**
     * Les règles en vigueur de ces catégories, si toutes ont une durée en mois et qu'aucune n'est gelée; rien
     * sinon, la raison étant consignée.
     */
    static Optional<List<RegleDeConservation>> reglesEnMois(SituationDeLaConservation situation,
                                                            List<CategorieDeConservation> visees,
                                                            List<String> raisons) {
        List<RegleDeConservation> regles = new ArrayList<>();
        for (CategorieDeConservation categorie : visees) {
            Optional<RegleDeConservation> regle = situation.calendrier().enVigueur(categorie.id(), situation.jour());
            if (regle.isEmpty() || !regle.get().termes().duree().estEnMois()) {
                raisons.add("« %s » : %s — rien n'en est épuré.".formatted(categorie.libelle(),
                        regle.map(RegleDeConservation::enClair).orElse(DureeDeConservation.aFixer().enClair())));
                return Optional.empty();
            }
            if (situation.gels().stream().anyMatch(gel -> gel.suspendLaCategorie(categorie.id()))) {
                raisons.add("« %s » est gelée : rien n'en est épuré.".formatted(categorie.libelle()));
                return Optional.empty();
            }
            regles.add(regle.get());
        }
        return Optional.of(regles);
    }

    static String fondement(List<RegleDeConservation> regles) {
        return regles.stream().map(regle -> "version %d : %s (%s)".formatted(regle.version(), regle.enClair(),
                regle.termes().referenceDApprobation())).collect(Collectors.joining("; "));
    }
}
