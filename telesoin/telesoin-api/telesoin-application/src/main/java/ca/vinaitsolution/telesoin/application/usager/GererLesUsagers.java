package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.conservation.DossiersEnLectureSeule;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.AnnuaireDossierClinique;
import ca.vinaitsolution.telesoin.domain.usager.ChangementDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.ModificationDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.LectureDeFichierDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RapprochementUsager;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Registre des usagers : créer, rechercher, rapatrier du dossier clinique, importer d'un fichier.
 *
 * <p>Il manquait une pièce sans laquelle rien ne s'enchaînait : <strong>aucun écran ne permettait de
 * créer un usager</strong>. L'inscription au suivi demandait un identifiant technique qu'il fallait
 * connaître par avance, et qui n'existait que dans les données de démonstration. En pratique, la
 * plateforme ne savait suivre que des personnes déjà présentes en base.
 *
 * <p>Trois voies d'entrée, dans l'ordre de fiabilité :
 *
 * <ol>
 *   <li><strong>le dossier clinique</strong> — l'identité y est celle que l'Établissement tient pour
 *       vraie, et le rapprochement par numéro d'assurance maladie évite les doublons ;</li>
 *   <li><strong>un fichier</strong> — pour un démarrage de cohorte, quand le raccordement au dossier
 *       clinique n'est pas encore fait ;</li>
 *   <li><strong>la saisie</strong> — pour le cas isolé, et parce qu'un système où l'on ne peut rien
 *       créer à la main devient inutilisable le jour où l'intégration tombe.</li>
 * </ol>
 *
 * <p>Toutes trois écrivent la <strong>même</strong> fiche, avec la même validation. Une voie
 * d'import qui contournerait les règles produirait des fiches que l'application refuserait ensuite
 * de modifier.
 */
public class GererLesUsagers {

    static final String CONSULTER_LES_ARCHIVES = "conservation.archives.consulter";

    private final DepotUsagers depot;
    private final DossiersEnLectureSeule archives;
    private final AnnuaireDossierClinique annuaire;
    private final Clock horloge;
    private final DepotHistoriqueDeLaFiche historique;

    /**
     * Le registre : les fiches, et les dossiers archivés que la liste courante écarte (ADR-0092).
     */
    public record Registre(DepotUsagers depot, DossiersEnLectureSeule archives) {
    }

    /**
     * @param historique historique de la fiche (critère 3.4) : une identité réécrite par une saisie, un
     *                   rapatriement ou un import y laisse sa valeur avant et après
     */
    public GererLesUsagers(Registre registre, AnnuaireDossierClinique annuaire, Clock horloge,
                           DepotHistoriqueDeLaFiche historique) {
        this.depot = registre.depot();
        this.archives = registre.archives();
        this.annuaire = annuaire;
        this.horloge = horloge;
        this.historique = historique;
    }

    /** Un registre sans dossier archivé. */
    public GererLesUsagers(DepotUsagers depot, AnnuaireDossierClinique annuaire, Clock horloge,
                           DepotHistoriqueDeLaFiche historique) {
        this(new Registre(depot, DossiersEnLectureSeule.AUCUN), annuaire, horloge, historique);
    }

    public record VueUsager(String identifiant, String nam, String namFormate, String nom,
                            String prenom, String nomAffichage, LocalDate dateDeNaissance,
                            String telephone, String courriel, String source, String libelleSource,
                            Instant creeA, Instant modifieA) {
    }

    public record Saisie(String nam, String nom, String prenom, LocalDate dateDeNaissance,
                         String telephone, String courriel) {
    }

    /** Compte rendu d'un import : ce qui a été créé, ce qui existait, ce qui a été refusé. */
    public record CompteRenduImport(String source, int lues, int creees, int deja, int refusees,
                                    List<LigneRefusee> refus, List<VueUsager> usagers) {
    }

    public record LigneRefusee(int numeroLigne, String motif) {
    }

    // ------------------------------------------------------------------ Registre local

    @Journalise(ActeJournalise.CONSULTER_LE_REGISTRE_DES_USAGERS)
    public Page<VueUsager> rechercher(ContexteAutorisation contexte, String terme,
                                      Pagination pagination) {
        contexte.exigerPermission("usager.usagers.consulter",
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE);
        return depot.rechercher(contexte, terme, pagination,
                DepotUsagers.Restriction.hors(archives.archives(contexte.etablissement())))
                .transformer(GererLesUsagers::versVue);
    }

    /**
     * Le filtre « archivés » (ADR-0092) : la même recherche, parmi les seuls dossiers archivés, retirés de la liste
     * courante — pour qui a la permission de consulter les archives.
     */
    @Journalise(ActeJournalise.CONSULTER_LE_REGISTRE_DES_USAGERS)
    public Page<VueUsager> rechercherLesArchives(ContexteAutorisation contexte, String terme,
                                                 Pagination pagination) {
        contexte.exigerPermission(CONSULTER_LES_ARCHIVES, Role.ROLE_TS_ADMINISTRATION);
        return depot.rechercher(contexte, terme, pagination,
                DepotUsagers.Restriction.parmi(archives.archives(contexte.etablissement())))
                .transformer(GererLesUsagers::versVue);
    }

    @Journalise(ActeJournalise.CONSULTER_LE_REGISTRE_DES_USAGERS)
    public VueUsager consulter(ContexteAutorisation contexte, IdentifiantUsager identifiant) {
        contexte.exigerPermission("usager.usagers.consulter",
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE);
        return versVue(depot.parIdentifiant(contexte, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.usager.aucune-fiche-usager",
                        "Aucune fiche pour cet usager.")));
    }

    @Journalise(ActeJournalise.INSCRIRE_USAGER)
    public VueUsager creer(ContexteAutorisation contexte, Saisie saisie) {
        contexte.exigerPermission("usager.usagers.inscrire", Role.ROLE_TS_INSCRIPTION);
        return versVue(enregistrer(contexte, versIdentite(saisie), SourceUsager.SAISIE_MANUELLE));
    }

    // ------------------------------------------------------- Dossier clinique informatisé

    public record VueAnnuaire(String source, List<VueIdentite> identites) {
    }

    public record VueIdentite(String nam, String namFormate, String nom, String prenom,
                              LocalDate dateDeNaissance, String telephone, String courriel,
                              boolean dejaInscrit) {
    }

    /**
     * Cherche dans le dossier clinique, en signalant qui est déjà inscrit.
     *
     * <p>Le drapeau « déjà inscrit » évite le geste le plus coûteux : rapatrier une seconde fois une
     * personne qu'on suit déjà, et scinder son historique clinique en deux fiches.
     */
    @Journalise(ActeJournalise.CONSULTER_LE_REGISTRE_DES_USAGERS)
    public VueAnnuaire chercherAuDossierClinique(ContexteAutorisation contexte, String terme) {
        contexte.exigerPermission("usager.usagers.inscrire", Role.ROLE_TS_INSCRIPTION);

        List<VueIdentite> identites = annuaire.rechercher(terme).stream()
                .map(identite -> new VueIdentite(
                        identite.nam().valeur(), identite.nam().formate(), identite.nom(),
                        identite.prenom(), identite.dateDeNaissance(), identite.telephone(),
                        identite.courriel(),
                        depot.parNam(contexte, identite.nam()).isPresent()))
                .toList();

        return new VueAnnuaire(annuaire.libelleSource(), identites);
    }

    /** Compare l'identité du dossier clinique et la fiche locale, sans rien modifier. */
    @Journalise(ActeJournalise.CONSULTER_LE_REGISTRE_DES_USAGERS)
    public RapprochementUsager comparer(ContexteAutorisation contexte, String nam) {
        contexte.exigerPermission("usager.usagers.inscrire", Role.ROLE_TS_INSCRIPTION);

        NumeroAssuranceMaladie numero = new NumeroAssuranceMaladie(nam);
        Usager.Identite source = annuaire.parNam(numero)
                .orElseThrow(() -> new RessourceIntrouvable(
                        "refus.application.usager.aucune-personne-portant-numero-dossier-clinique", "Aucune personne portant ce numéro dans le dossier clinique."));

        return RapprochementUsager.comparer(source, depot.parNam(contexte, numero));
    }

    /**
     * Rapatrie une personne du dossier clinique.
     *
     * <p>Refuse d'écraser une fiche divergente sans arbitrage explicite : l'équipe a pu corriger un
     * téléphone que le dossier n'a pas encore, et l'écrasement le perdrait sans trace. L'appelant
     * consulte alors le rapprochement, tranche, et confirme.
     */
    @Journalise(ActeJournalise.INSCRIRE_USAGER)
    public VueUsager rapatrier(ContexteAutorisation contexte, String nam, boolean ecraserLesEcarts) {
        contexte.exigerPermission("usager.usagers.inscrire", Role.ROLE_TS_INSCRIPTION);

        NumeroAssuranceMaladie numero = new NumeroAssuranceMaladie(nam);
        Usager.Identite source = annuaire.parNam(numero)
                .orElseThrow(() -> new RessourceIntrouvable(
                        "refus.application.usager.aucune-personne-portant-numero-dossier-clinique", "Aucune personne portant ce numéro dans le dossier clinique."));

        Optional<Usager> local = depot.parNam(contexte, numero);
        RapprochementUsager rapprochement = RapprochementUsager.comparer(source, local);

        if (rapprochement.demandeUnArbitrage() && !ecraserLesEcarts) {
            throw new RegleMetierViolee(
                    "refus.application.usager.fiche-locale-differe-dossier-clinique-examinez", "La fiche locale diffère du dossier clinique : examinez les écarts et "
                            + "confirmez la mise à jour avant de rapatrier.");
        }
        return versVue(enregistrer(contexte, source, SourceUsager.DOSSIER_CLINIQUE));
    }

    // ------------------------------------------------------------------- Import de fichier

    /**
     * Colonnes qu'attend l'import, telles que l'écran du registre les documente.
     *
     * <p>Aucune donnée d'usager n'y figure, mais l'adresse sert l'écran du registre : elle s'ouvre à
     * qui consulte le registre, ce qui permet à la porte du transport de ne plus filtrer par rôle
     * codé (DYN-09) sans ouvrir l'écran à quiconque a une session.
     */
    public List<String> colonnesDImport(ContexteAutorisation contexte) {
        contexte.exigerPermission("usager.usagers.consulter",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION);
        return LectureDeFichierDUsagers.colonnesAttendues();
    }

    /**
     * Importe un fichier d'usagers.
     *
     * <p>Le compte rendu distingue trois issues par ligne, et c'est ce qui rend l'import utilisable :
     * <strong>créée</strong>, <strong>déjà présente</strong> — la ligne est mise à jour, non
     * dupliquée — et <strong>refusée</strong>, avec son numéro de ligne et la raison. Un import qui
     * annoncerait « terminé » sans dire ce qu'il a écarté ferait croire à une cohorte complète.
     */
    @Journalise(ActeJournalise.INSCRIRE_USAGER)
    public CompteRenduImport importerUnFichier(ContexteAutorisation contexte, String contenu) {
        contexte.exigerPermission("usager.usagers.inscrire", Role.ROLE_TS_INSCRIPTION);

        LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire(contenu);

        List<VueUsager> enregistres = new ArrayList<>();
        int creees = 0;
        int deja = 0;

        for (LectureDeFichierDUsagers.LigneLue ligne : compte.lignes()) {
            if (!ligne.estLisible()) {
                continue;
            }
            boolean existait = depot.parNam(contexte, ligne.identite().nam()).isPresent();
            enregistres.add(versVue(enregistrer(contexte, ligne.identite(), SourceUsager.FICHIER)));
            if (existait) {
                deja++;
            } else {
                creees++;
            }
        }

        List<LigneRefusee> refus = compte.refusees().stream()
                .map(ligne -> new LigneRefusee(ligne.numeroLigne(), ligne.refus()))
                .toList();

        return new CompteRenduImport("Fichier (séparateur « %s »)".formatted(compte.separateur()),
                compte.lignes().size(), creees, deja, refus.size(), refus, enregistres);
    }

    // ------------------------------------------------------------------------------ Interne

    /**
     * Crée ou met à jour la fiche, en conservant l'identifiant technique existant.
     *
     * <p>C'est le point sur lequel tout repose : un import répété doit retrouver la même personne.
     * Sans ce rapprochement par numéro d'assurance maladie, chaque exécution créerait une fiche, et
     * les mesures d'une même personne se répartiraient entre plusieurs dossiers — un défaut qu'on ne
     * découvre qu'au moment d'analyser, quand il est trop tard pour le défaire.
     */
    private Usager enregistrer(ContexteAutorisation contexte, Usager.Identite identite,
                               SourceUsager source) {
        Instant maintenant = horloge.instant();
        List<ChangementDeChamp> changements = new ArrayList<>();

        Usager usager = depot.parNam(contexte, identite.nam())
                .map(existant -> {
                    Usager.Identite avant = existant.identite();
                    existant.decrire(identite, source, maintenant);
                    changements.addAll(ChangementDeChamp.deLIdentite(avant, existant.identite()));
                    return existant;
                })
                .orElseGet(() -> Usager.inscrire(contexte.etablissement(), identite, source,
                        maintenant, contexte.identifiantUtilisateur()));

        depot.enregistrer(usager);
        // Après la fiche, non avant : une version d'historique ne doit jamais décrire un changement
        // que le registre aurait refusé d'enregistrer.
        if (!changements.isEmpty()) {
            historique.ajouter(new ModificationDeLaFiche(usager.identifiant(), usager.etablissement(),
                    contexte.identifiantUtilisateur(), maintenant, changements));
        }
        return usager;
    }

    private static Usager.Identite versIdentite(Saisie saisie) {
        return new Usager.Identite(new NumeroAssuranceMaladie(saisie.nam()), saisie.nom(),
                saisie.prenom(), saisie.dateDeNaissance(), saisie.telephone(), saisie.courriel());
    }

    private static VueUsager versVue(Usager usager) {
        return new VueUsager(
                usager.identifiant().toString(),
                usager.nam().valeur(),
                usager.nam().formate(),
                usager.nom(),
                usager.prenom(),
                usager.nomAffichage(),
                usager.dateDeNaissance(),
                usager.telephone().orElse(null),
                usager.courriel().orElse(null),
                usager.source().name(),
                usager.source().libelle(),
                usager.creeA(),
                usager.modifieA().orElse(null));
    }
}
