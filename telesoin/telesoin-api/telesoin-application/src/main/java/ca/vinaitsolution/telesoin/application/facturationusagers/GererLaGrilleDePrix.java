package ca.vinaitsolution.telesoin.application.facturationusagers;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotGrillesDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.GrilleDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ItemDuBordereau;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ModeleDeLicence;
import ca.vinaitsolution.telesoin.domain.facturationusagers.Montant;
import ca.vinaitsolution.telesoin.domain.facturationusagers.PrixDeLItem;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * US-630 (ADR-0250) — l'exploitation de la plateforme saisit, pour chaque établissement, le modèle de licence retenu
 * au bordereau et le coût unitaire annuel de ses items par année du contrat (items 5 à 12), avec les volumes prévus.
 *
 * <p>Chaque saisie <strong>ajoute une version</strong>; aucune ne se réécrit. Les prix sont ceux du bordereau
 * déposé : le code n'en sème aucun.
 */
public class GererLaGrilleDePrix {

    private final DepotEtablissements etablissements;
    private final DepotGrillesDePrix grilles;
    private final Clock horloge;

    public GererLaGrilleDePrix(DepotEtablissements etablissements, DepotGrillesDePrix grilles, Clock horloge) {
        this.etablissements = etablissements;
        this.grilles = grilles;
        this.horloge = horloge;
    }

    /** Un prix saisi : le numéro de l'item (5 à 12), l'année du contrat, le coût en texte décimal, le volume. */
    public record SaisieDePrix(int item, int annee, String coutUnitaireAnnuel, Long volume) {
    }

    public record SaisieDeGrille(ModeleDeLicence modele, List<SaisieDePrix> prix, int seuilDAlerte) {
    }

    public record VueDePrix(int item, int annee, String coutUnitaireAnnuel, Long volume) {
    }

    /** Une version de la grille. */
    public record VueDeGrille(int version, String modele, int seuilDAlerte, Instant saisieLe, String saisiePar,
                              List<VueDePrix> prix) {
    }

    /**
     * La grille en vigueur et ses versions antérieures.
     *
     * @param enVigueur {@code null} tant qu'aucune grille n'est saisie
     */
    public record VueDesGrilles(String etablissement, VueDeGrille enVigueur, List<VueDeGrille> versions) {
    }

    public VueDesGrilles consulter(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return vue(inscrit(code));
    }

    @Journalise(ActeJournalise.DEFINIR_LA_GRILLE_DE_PRIX)
    public VueDesGrilles definir(ContexteAutorisation contexte, @EtablissementVise String code,
                                 SaisieDeGrille saisie) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = inscrit(code);
        if (saisie == null || saisie.modele() == null) {
            throw new RegleMetierViolee("refus.application.facturationusagers.modele-de-licence-requis",
                    "Choisissez le modèle de licence du bordereau : utilisateurs ou usagers.");
        }
        List<PrixDeLItem> prix = (saisie.prix() == null ? List.<SaisieDePrix>of() : saisie.prix()).stream()
                .map(GererLaGrilleDePrix::prix).toList();
        Instant maintenant = horloge.instant();
        String auteur = contexte.identifiantUtilisateur();
        GrilleDePrix nouvelle = grilles.enVigueur(etablissement)
                .map(grille -> grille.suivante(saisie.modele(), prix, saisie.seuilDAlerte(), maintenant, auteur))
                .orElseGet(() -> new GrilleDePrix(etablissement, 1, saisie.modele(), prix, saisie.seuilDAlerte(),
                        maintenant, auteur));
        grilles.ajouter(nouvelle);
        return vue(etablissement);
    }

    private static PrixDeLItem prix(SaisieDePrix saisie) {
        ItemDuBordereau item = Arrays.stream(ItemDuBordereau.values())
                .filter(candidat -> candidat.numero() == saisie.item()).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.application.facturationusagers.item-inconnu",
                        "L'item {{item}} n'est pas un item de licence du bordereau (5 à 12).",
                        ParametreDeRefus.texte("item", String.valueOf(saisie.item()))));
        return new PrixDeLItem(item, saisie.annee(), Montant.de(saisie.coutUnitaireAnnuel()), saisie.volume());
    }

    private VueDesGrilles vue(IdentifiantEtablissement etablissement) {
        List<VueDeGrille> versions = grilles.versions(etablissement).stream().map(GererLaGrilleDePrix::vue).toList();
        return new VueDesGrilles(etablissement.code(), versions.isEmpty() ? null : versions.get(0), versions);
    }

    private static VueDeGrille vue(GrilleDePrix grille) {
        return new VueDeGrille(grille.version(), grille.modele().name(), grille.seuilDAlerte(), grille.saisieLe(),
                grille.saisiePar(), grille.prix().stream().map(prix -> new VueDePrix(prix.item().numero(),
                        prix.annee(), prix.coutUnitaireAnnuel().toString(), prix.volume())).toList());
    }

    private IdentifiantEtablissement inscrit(String code) {
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(etablissement).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.tenant.aucun-etablissement-inscrit-sous-code",
                    "Aucun établissement inscrit sous le code « {{code}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return etablissement;
    }
}
