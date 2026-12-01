package ca.vinaitsolution.telesoin.application.exercice;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.exercice.ChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.MouvementDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Administration de la consignation par champ d'exercice (Devis 4.1, 4.7; ADR-0039) : quels champs
 * d'exercice ouvrent un type de note ou un formulaire clinique, si sa correction exige un motif, et quels
 * champs l'établissement reconnaît à chaque compte.
 *
 * <p>Les champs d'exercice sont les valeurs du référentiel « profession » : l'établissement les nomme,
 * les complète et les désactive sans livraison. Seule l'administration les attribue — jamais la personne
 * elle-même, dont le profil reste un renseignement d'affichage.
 */
public class AdministrerLaConsignation {

    static final String PERMISSION = "identite.exercice.administrer";

    private final Ports ports;
    private final ConsulterLesReferentiels referentiels;
    private final Map<NatureDeConsignation, CatalogueDeConsignation> catalogues;
    private final Clock horloge;

    /** Les registres que l'administration lit et complète, regroupés pour garder un constructeur court. */
    public record Ports(DepotReglesDeConsignation regles, DepotChampsDExercice champs, DepotComptes comptes) {
    }

    /**
     * @param catalogues un par catégorie d'information clinique que les modules offrent (ADR-0056); une
     *                   nature sans catalogue ne se règle pas
     */
    public AdministrerLaConsignation(Ports ports, ConsulterLesReferentiels referentiels,
                                     List<CatalogueDeConsignation> catalogues, Clock horloge) {
        this.ports = ports;
        this.referentiels = referentiels;
        this.catalogues = new EnumMap<>(NatureDeConsignation.class);
        catalogues.forEach(catalogue -> this.catalogues.put(catalogue.nature(), catalogue));
        this.horloge = horloge;
    }

    /** Ce que l'administration décide pour un type d'information. */
    public record Definition(NatureDeConsignation nature, String reference, Set<UUID> champs,
                             boolean motifDeCorrectionExige) {
    }

    /** Un champ d'exercice, lu avec son libellé d'aujourd'hui — même désactivé, il se relit. */
    public record VueChamp(String identifiant, String code, String libelle, boolean actif) {
    }

    public record VueRegle(NatureDeConsignation nature, String reference, List<VueChamp> champs,
                           boolean motifDeCorrectionExige, String definiePar, Instant definieA) {
    }

    public record VueMouvement(VueChamp champ, boolean attribution, String par, Instant le) {
    }

    /** Les champs que détient un compte, et le registre qui les explique. */
    public record VueChampsDuCompte(String compte, List<VueChamp> champs, List<VueMouvement> mouvements) {
    }

    /**
     * Ce qu'une règle peut désigner aujourd'hui, par catégorie d'information clinique, dans l'ordre des
     * natures : l'écran le propose en liste plutôt que de laisser saisir un identifiant ou un code.
     */
    public List<CatalogueDeConsignation.ReferenceConsignable> references(ContexteAutorisation contexte) {
        contexte.exigerPermission(PERMISSION, Role.ROLE_TS_ADMINISTRATION);
        return catalogues.values().stream()
                .flatMap(catalogue -> catalogue.references(contexte.etablissement()).stream())
                .toList();
    }

    /** Les règles définies par l'établissement; un type absent suit la règle par défaut. */
    public List<VueRegle> regles(ContexteAutorisation contexte) {
        contexte.exigerPermission(PERMISSION, Role.ROLE_TS_ADMINISTRATION);
        Referentiel professions = professions(contexte);
        return ports.regles().enVigueur(contexte.etablissement()).stream()
                .sorted(Comparator.comparing(RegleDeConsignation::nature).thenComparing(RegleDeConsignation::reference))
                .map(regle -> versVue(regle, professions))
                .toList();
    }

    /** Définit la règle d'un type d'information, par une définition nouvelle qui remplace la précédente. */
    @Journalise(ActeJournalise.DEFINIR_UNE_REGLE_DE_CONSIGNATION)
    public VueRegle definir(ContexteAutorisation contexte, Definition definition) {
        contexte.exigerPermission(PERMISSION, Role.ROLE_TS_ADMINISTRATION);
        if (definition.nature() == null) {
            throw new RegleMetierViolee("refus.application.exercice.regle-designe-categorie-information-clinique",
                    "Une règle désigne une catégorie d'information clinique.");
        }
        String reference = referenceVerifiee(contexte, definition.nature(), definition.reference());
        Set<IdentifiantValeur> champs = (definition.champs() == null ? Set.<UUID>of() : definition.champs()).stream()
                .map(champ -> referentiels.exigerActive(contexte.etablissement(), referentielDesChamps(), champ).id())
                .collect(Collectors.toSet());
        RegleDeConsignation regle = new RegleDeConsignation(contexte.etablissement(), definition.nature(), reference,
                champs, definition.motifDeCorrectionExige(), Optional.of(signature(contexte)));
        ports.regles().definir(regle);
        return versVue(regle, professions(contexte));
    }

    public VueChampsDuCompte champsDe(ContexteAutorisation contexte, String compte) {
        contexte.exigerPermission(PERMISSION, Role.ROLE_TS_ADMINISTRATION);
        return vueDuCompte(contexte, exigerCompte(contexte, compte));
    }

    /** Reconnaît un champ d'exercice à un compte; le reconnaître de nouveau n'inscrit rien. */
    @Journalise(ActeJournalise.ADMINISTRER_LES_CHAMPS_D_EXERCICE)
    public VueChampsDuCompte attribuer(ContexteAutorisation contexte, String compte, UUID champ) {
        contexte.exigerPermission(PERMISSION, Role.ROLE_TS_ADMINISTRATION);
        String titulaire = exigerCompte(contexte, compte);
        IdentifiantValeur valeur = referentiels.exigerActive(contexte.etablissement(), referentielDesChamps(), champ)
                .id();
        inscrireSiEffectif(contexte, titulaire, valeur, true);
        return vueDuCompte(contexte, titulaire);
    }

    /** Retire un champ d'exercice à un compte, en ajout seul; le retirer s'il est absent n'inscrit rien. */
    @Journalise(ActeJournalise.ADMINISTRER_LES_CHAMPS_D_EXERCICE)
    public VueChampsDuCompte retirer(ContexteAutorisation contexte, String compte, UUID champ) {
        contexte.exigerPermission(PERMISSION, Role.ROLE_TS_ADMINISTRATION);
        String titulaire = exigerCompte(contexte, compte);
        if (champ == null) {
            throw new RegleMetierViolee("refus.application.exercice.champ-exercice-retirer-obligatoire",
                    "Le champ d'exercice à retirer est obligatoire.");
        }
        // Une valeur désactivée se retire encore : c'est même la première chose à faire.
        IdentifiantValeur valeur = professions(contexte).valeur(new IdentifiantValeur(champ)).id();
        inscrireSiEffectif(contexte, titulaire, valeur, false);
        return vueDuCompte(contexte, titulaire);
    }

    private void inscrireSiEffectif(ContexteAutorisation contexte, String compte, IdentifiantValeur champ,
                                    boolean attribution) {
        ChampsDExercice actuels = ChampsDExercice.rejouer(ports.champs().mouvements(contexte.etablissement(), compte));
        if (actuels.contient(champ) != attribution) {
            ports.champs().inscrire(new MouvementDExercice(contexte.etablissement(), compte, champ, attribution,
                    signature(contexte)));
        }
    }

    private VueChampsDuCompte vueDuCompte(ContexteAutorisation contexte, String compte) {
        List<MouvementDExercice> mouvements = ports.champs().mouvements(contexte.etablissement(), compte);
        Referentiel professions = professions(contexte);
        return new VueChampsDuCompte(compte,
                ChampsDExercice.rejouer(mouvements).valeurs().stream().map(champ -> vueChamp(professions, champ))
                        .sorted(Comparator.comparing(VueChamp::libelle)).toList(),
                mouvements.stream().map(mouvement -> new VueMouvement(vueChamp(professions, mouvement.champ()),
                        mouvement.attribution(), mouvement.signature().par(), mouvement.signature().le())).toList());
    }

    private String exigerCompte(ContexteAutorisation contexte, String compte) {
        if (compte == null || compte.isBlank()) {
            throw new RegleMetierViolee("refus.application.exercice.compte-obligatoire", "Le compte est obligatoire.");
        }
        return ports.comptes().parIdentifiantDeConnexion(compte.strip())
                .filter(trouve -> trouve.etablissement().equals(contexte.etablissement()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.exercice.compte-introuvable-etablissement",
                        "Compte introuvable dans cet établissement."))
                .identifiant();
    }

    private String referenceVerifiee(ContexteAutorisation contexte, NatureDeConsignation nature, String saisie) {
        if (saisie == null || saisie.isBlank()) {
            throw new RegleMetierViolee("refus.application.exercice.regle-designe-type-note-formulaire-type-plan",
                    "Une règle désigne son type de note, son formulaire, son type de plan ou "
                    + "son paramètre.");
        }
        CatalogueDeConsignation catalogue = catalogues.get(nature);
        if (catalogue == null) {
            throw new RegleMetierViolee("refus.application.exercice.aucun-module-service-offre-categorie-information-clinique",
                    "Aucun module en service n'offre cette catégorie d'information clinique.");
        }
        return catalogue.exigerConnue(contexte.etablissement(), saisie);
    }

    private SignatureDeVersion signature(ContexteAutorisation contexte) {
        return new SignatureDeVersion(contexte.identifiantUtilisateur(), horloge.instant());
    }

    private Referentiel professions(ContexteAutorisation contexte) {
        return referentiels.referentiel(contexte.etablissement(), referentielDesChamps());
    }

    private static String referentielDesChamps() {
        return ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION;
    }

    private static VueRegle versVue(RegleDeConsignation regle, Referentiel professions) {
        return new VueRegle(regle.nature(), regle.reference(),
                regle.champsAutorises().stream().map(champ -> vueChamp(professions, champ))
                        .sorted(Comparator.comparing(VueChamp::libelle)).toList(),
                regle.motifDeCorrectionExige(),
                regle.definition().map(SignatureDeVersion::par).orElse(null),
                regle.definition().map(SignatureDeVersion::le).orElse(null));
    }

    private static VueChamp vueChamp(Referentiel professions, IdentifiantValeur champ) {
        ValeurDeReferentiel valeur = professions.valeur(champ);
        return new VueChamp(champ.valeur().toString(), valeur.code(), valeur.libelles().francais(), valeur.active());
    }
}
