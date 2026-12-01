package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AdresseDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.ChangementDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.PersonneRessource;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import ca.vinaitsolution.telesoin.domain.usager.VersionDeLaFiche;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * La fiche usager SAD (critères 3.2 et 3.4 du Devis, ADR-0026) : la consulter en une synthèse, la
 * modifier, et relire son historique champ par champ.
 *
 * <p>La fiche complète l'identité du registre (NAM, nom, prénom, naissance, coordonnées) sans la
 * dupliquer : l'identité reste au registre, qui la rapproche du dossier clinique; la fiche y ajoute
 * numéro de dossier, langue, préférences, adresses, personnes-ressources et identifiants sources.
 * Chaque modification de l'une ou de l'autre entre à l'historique, avec sa valeur avant et après.
 */
public class GererLaFicheUsager {

    static final List<String> REFERENTIELS = List.of(ReferentielsDeLaFiche.LANGUE,
            ReferentielsDeLaFiche.TYPE_D_ADRESSE, ReferentielsDeLaFiche.LIEN_AVEC_L_USAGER,
            ReferentielsDeLaFiche.ROLE_DE_PERSONNE_RESSOURCE, ReferentielsDeLaFiche.SYSTEME_SOURCE);

    private final DepotUsagers usagers;
    private final DepotFichesUsager fiches;
    private final DepotHistoriqueDeLaFiche historique;
    private final ConsulterLesReferentiels referentiels;
    private final CalendrierDesEtablissements calendrier;

    public GererLaFicheUsager(DepotUsagers usagers, DepotFichesUsager fiches, DepotHistoriqueDeLaFiche historique,
                              ConsulterLesReferentiels referentiels, CalendrierDesEtablissements calendrier) {
        this.usagers = usagers;
        this.fiches = fiches;
        this.historique = historique;
        this.referentiels = referentiels;
        this.calendrier = calendrier;
    }

    // ------------------------------------------------------------------------------ Commandes

    /**
     * Le contenu de la fiche tel que l'écran l'enregistre, en entier.
     *
     * @param version version de la fiche que l'auteur avait sous les yeux (0 pour une fiche jamais enregistrée)
     */
    public record CommandeFiche(int version, String numeroDeDossier, UUID langue, String preferences,
                                List<CommandeAdresse> adresses, List<CommandePersonne> personnesRessources,
                                List<CommandeIdentifiant> identifiantsSources) {
    }

    public record CommandeAdresse(UUID type, String adresseCivique, String complement, String municipalite,
                                  String province, String codePostal, boolean lieuDePrestation, String indications) {
    }

    public record CommandePersonne(String nom, UUID lien, UUID role, String telephone, String courriel) {
    }

    public record CommandeIdentifiant(UUID systeme, String valeur) {
    }

    // ---------------------------------------------------------------------------------- Vues

    public record VueIdentite(String nam, String namFormate, String nom, String prenom, String nomAffichage,
                              LocalDate dateDeNaissance, String telephone, String courriel, String source,
                              String libelleSource, Instant creeA, String creePar, Instant modifieA) {
    }

    public record VueAdresse(VueChoix type, String adresseCivique, String complement, String municipalite,
                             String province, String codePostal, boolean lieuDePrestation, String indications) {
    }

    public record VuePersonne(String nom, VueChoix lien, VueChoix role, String telephone, String courriel) {
    }

    public record VueIdentifiant(VueChoix systeme, String valeur) {
    }

    /** La fiche synthèse : l'identité du registre et le contenu SAD, en une lecture. */
    public record VueFiche(String usager, VueIdentite identite, int version, String numeroDeDossier, VueChoix langue,
                           String preferences, List<VueAdresse> adresses, List<VuePersonne> personnesRessources,
                           List<VueIdentifiant> identifiantsSources) {
    }

    public record VueChangement(String champ, String libelle, String avant, String apres) {
    }

    public record VueVersion(int numero, String auteur, Instant survenueA, List<VueChangement> changements) {
    }

    // ------------------------------------------------------------------------------- Actes

    @Journalise(ActeJournalise.CONSULTER_LA_FICHE_USAGER)
    public VueFiche consulter(ContexteAutorisation contexte, IdentifiantUsager usager) {
        exigerLaConsultation(contexte);
        return vue(contexte, existant(contexte, usager));
    }

    /**
     * Enregistre la fiche entière. Rien ne s'écrit si rien ne change; un choix nouveau doit porter sur
     * une valeur active; numéro de dossier et identifiants sources ne désignent qu'un usager.
     */
    @Journalise(ActeJournalise.MODIFIER_LA_FICHE_USAGER)
    public VueFiche modifier(ContexteAutorisation contexte, IdentifiantUsager usager, CommandeFiche commande) {
        contexte.exigerPermission("usager.fiches.modifier", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION);
        Usager personne = existant(contexte, usager);
        FicheUsager actuelle = ficheDe(contexte, usager);
        ContenuDeLaFiche nouveau = contenu(commande);
        nouveau.choixNouveauxDepuis(actuelle.contenu()).forEach(choix -> referentiels.exigerActive(
                contexte.etablissement(), choix.type(), choix.valeur().valeur()));
        exigerLesIdentifiantsLibres(contexte, usager, actuelle.contenu(), nouveau);
        ValeursDeLaFiche valeurs = ValeursDeLaFiche.charger(referentiels, contexte.etablissement(), REFERENTIELS);
        actuelle.reviser(commande.version(), nouveau, valeurs::libelle, contexte.identifiantUtilisateur(),
                calendrier.horlogeDe(contexte.etablissement()).instant()).ifPresent(fiches::enregistrer);
        return vue(contexte, personne);
    }

    /** L'historique de la fiche, identité comprise, de la version la plus récente à la plus ancienne. */
    @Journalise(ActeJournalise.CONSULTER_LA_FICHE_USAGER)
    public List<VueVersion> historique(ContexteAutorisation contexte, IdentifiantUsager usager) {
        exigerLaConsultation(contexte);
        existant(contexte, usager);
        return historique.deLUsager(contexte, usager).stream().map(GererLaFicheUsager::vue).toList();
    }

    // ------------------------------------------------------------------------------ Interne

    private Usager existant(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return usagers.parIdentifiant(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.usager.aucune-fiche-usager",
                        "Aucune fiche pour cet usager."));
    }

    private FicheUsager ficheDe(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return fiches.deLUsager(contexte, usager).orElseGet(() -> FicheUsager.vierge(usager, contexte.etablissement()));
    }

    private void exigerLesIdentifiantsLibres(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             ContenuDeLaFiche precedent, ContenuDeLaFiche nouveau) {
        nouveau.numeroDeDossier().filter(numero -> !precedent.numeroDeDossier().equals(Optional.of(numero)))
                .flatMap(numero -> fiches.porteurDuNumeroDeDossier(contexte, numero))
                .filter(porteur -> !porteur.equals(usager)).ifPresent(porteur -> {
                    throw new RegleMetierViolee("refus.application.usager.numero-dossier-deja-celui-autre-usager",
                            "Ce numéro de dossier est déjà celui d'un autre usager.");
                });
        for (IdentifiantSource identifiant : nouveau.identifiantsAjoutesDepuis(precedent)) {
            fiches.porteurDeLIdentifiant(contexte, identifiant).filter(porteur -> !porteur.equals(usager))
                    .ifPresent(porteur -> {
                        throw new RegleMetierViolee("refus.application.usager.identifiant-source-deja-celui-autre-usager",
                                "L'identifiant source « {{identifiant}} » est déjà celui d'un autre usager.",
                                ParametreDeRefus.texte("identifiant", String.valueOf(identifiant.valeur())));
                    });
        }
    }

    private VueFiche vue(ContexteAutorisation contexte, Usager usager) {
        FicheUsager fiche = ficheDe(contexte, usager.identifiant());
        ValeursDeLaFiche valeurs = ValeursDeLaFiche.charger(referentiels, contexte.etablissement(), REFERENTIELS);
        ContenuDeLaFiche contenu = fiche.contenu();
        return new VueFiche(usager.identifiant().toString(), identite(usager), fiche.version(),
                contenu.numeroDeDossier().orElse(null), contenu.langue().map(valeurs::choix).orElse(null),
                contenu.preferences().orElse(null),
                contenu.adresses().stream().map(adresse -> vue(adresse, valeurs)).toList(),
                contenu.personnesRessources().stream().map(personne -> vue(personne, valeurs)).toList(),
                contenu.identifiantsSources().stream()
                        .map(identifiant -> new VueIdentifiant(valeurs.choix(identifiant.systeme()), identifiant.valeur()))
                        .toList());
    }

    private static VueIdentite identite(Usager usager) {
        return new VueIdentite(usager.nam().valeur(), usager.nam().formate(), usager.nom(), usager.prenom(),
                usager.nomAffichage(), usager.dateDeNaissance(), usager.telephone().orElse(null),
                usager.courriel().orElse(null), usager.source().name(), usager.source().libelle(), usager.creeA(),
                usager.creePar(), usager.modifieA().orElse(null));
    }

    private static VueAdresse vue(AdresseDeLUsager adresse, ValeursDeLaFiche valeurs) {
        return new VueAdresse(valeurs.choix(adresse.type()), adresse.adresseCivique(), adresse.complement().orElse(null),
                adresse.municipalite(), adresse.province().orElse(null), adresse.codePostal().orElse(null),
                adresse.lieuDePrestation(), adresse.indications().orElse(null));
    }

    private static VuePersonne vue(PersonneRessource personne, ValeursDeLaFiche valeurs) {
        return new VuePersonne(personne.nom(), valeurs.choix(personne.lien()), valeurs.choix(personne.role()),
                personne.telephone().orElse(null), personne.courriel().orElse(null));
    }

    private static VueVersion vue(VersionDeLaFiche version) {
        return new VueVersion(version.numero(), version.modification().auteur(), version.modification().survenueA(),
                version.modification().changements().stream().map(GererLaFicheUsager::vue).toList());
    }

    private static VueChangement vue(ChangementDeChamp changement) {
        return new VueChangement(changement.champ(), changement.libelle(), changement.avant(), changement.apres());
    }

    private static ContenuDeLaFiche contenu(CommandeFiche commande) {
        return new ContenuDeLaFiche(Optional.ofNullable(commande.numeroDeDossier()),
                Optional.ofNullable(commande.langue()).map(IdentifiantValeur::new),
                Optional.ofNullable(commande.preferences()),
                liste(commande.adresses(), GererLaFicheUsager::adresse),
                liste(commande.personnesRessources(), GererLaFicheUsager::personne),
                liste(commande.identifiantsSources(), GererLaFicheUsager::identifiant));
    }

    private static AdresseDeLUsager adresse(CommandeAdresse saisie) {
        return new AdresseDeLUsager(valeur(saisie.type()), saisie.adresseCivique(),
                Optional.ofNullable(saisie.complement()), saisie.municipalite(), Optional.ofNullable(saisie.province()),
                Optional.ofNullable(saisie.codePostal()), saisie.lieuDePrestation(),
                Optional.ofNullable(saisie.indications()));
    }

    private static PersonneRessource personne(CommandePersonne saisie) {
        return new PersonneRessource(saisie.nom(), valeur(saisie.lien()), valeur(saisie.role()),
                Optional.ofNullable(saisie.telephone()), Optional.ofNullable(saisie.courriel()));
    }

    private static IdentifiantSource identifiant(CommandeIdentifiant saisie) {
        return new IdentifiantSource(valeur(saisie.systeme()), saisie.valeur());
    }

    private static IdentifiantValeur valeur(UUID id) {
        return id == null ? null : new IdentifiantValeur(id);
    }

    private static <S, T> List<T> liste(List<S> saisies, Function<S, T> conversion) {
        return saisies == null ? List.of() : saisies.stream().map(conversion).toList();
    }

    private static void exigerLaConsultation(ContexteAutorisation contexte) {
        contexte.exigerPermission("usager.fiches.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION,
                Role.ROLE_TS_PILOTAGE);
    }
}
