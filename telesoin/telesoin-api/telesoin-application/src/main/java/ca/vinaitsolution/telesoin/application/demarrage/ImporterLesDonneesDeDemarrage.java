package ca.vinaitsolution.telesoin.application.demarrage;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.conservation.DossiersEnLectureSeule;
import ca.vinaitsolution.telesoin.domain.demarrage.ColonneDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.ConnaissancesDuDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.ControleDuDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.DepotRapportsDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.EcritureAtomique;
import ca.vinaitsolution.telesoin.domain.demarrage.FichierDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.IssueDeLigne;
import ca.vinaitsolution.telesoin.domain.demarrage.IssueDuSuivi;
import ca.vinaitsolution.telesoin.domain.demarrage.LigneControlee;
import ca.vinaitsolution.telesoin.domain.demarrage.RapportDeDemarrage;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.DepotRedactionProtocoles;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Importation initiale des dossiers de démarrage (critère 19.13, ADR-0128) : les usagers, et pour chacun le suivi qui
 * fait son dossier de départ — protocole publié, version, équipe responsable.
 *
 * <p>Deux temps, et le même contrôle dans les deux : la <strong>simulation</strong> n'écrit rien et dit ce que
 * l'exécution ferait; l'<strong>exécution</strong> rejoue le contrôle — le registre a pu changer depuis — puis écrit, en
 * une transaction, les fiches nouvelles, les suivis à ouvrir et son rapport. Rejouer le même fichier ne crée rien de
 * plus : chaque personne est rapprochée par son NAM ({@code RapprochementUsager}), et un suivi identique déjà ouvert
 * n'est pas rouvert.
 *
 * <p>Ce qui n'est pas repris, et pourquoi, est dit dans l'ADR-0128 : les consentements — un consentement se recueille
 * auprès de la personne, il ne se recopie pas d'un tableur — et les adresses, que la fiche structure par référentiel.
 */
public class ImporterLesDonneesDeDemarrage {

    static final String IMPORTER = "prise-en-charge.demarrage.importer";
    /** Les rapports montrés dans la liste : au démarrage, un établissement en produit quelques dizaines. */
    static final int RAPPORTS_MONTRES = 50;

    private final Registres registres;
    private final Referentiels referentiels;
    private final Ecriture ecriture;
    private final CalendrierDesEtablissements calendrier;

    /** Le registre des usagers, leurs suivis et leurs dossiers archivés. */
    public record Registres(DepotUsagers usagers, DepotEpisodesSuivi suivis, DossiersEnLectureSeule archives) {
    }

    /**
     * Ce que les codes du fichier désignent : protocoles publiés, équipes; et si la télésurveillance, qui seule
     * ouvre un protocole, est offerte à l'établissement du contexte (ADR-0166).
     */
    public record Referentiels(DepotRedactionProtocoles protocoles, DepotOrganisation organisation,
                               Predicate<ContexteAutorisation> telesuiviOffert) {
    }

    /** Où et comment l'exécution écrit. */
    public record Ecriture(DepotRapportsDeDemarrage rapports, EcritureAtomique transaction,
                           Supplier<UUID> identifiants) {
    }

    /** Une colonne du format : son nom, et si elle est requise. */
    public record VueColonne(String nom, boolean requise) {
    }

    /** Le format documenté : colonnes, et le gabarit à remplir (en-tête et une ligne d'exemple). */
    public record VueFormat(List<VueColonne> colonnes, List<String> entete, List<String> exemple) {
    }

    public ImporterLesDonneesDeDemarrage(Registres registres, Referentiels referentiels, Ecriture ecriture,
                                         CalendrierDesEtablissements calendrier) {
        this.registres = registres;
        this.referentiels = referentiels;
        this.ecriture = ecriture;
        this.calendrier = calendrier;
    }

    /** Le format du fichier : il ne lit aucune donnée de l'établissement. */
    public VueFormat format(ContexteAutorisation contexte) {
        exiger(contexte);
        return new VueFormat(Arrays.stream(ColonneDeDemarrage.values())
                .map(colonne -> new VueColonne(colonne.nom(), colonne.estRequise())).toList(),
                ColonneDeDemarrage.entete(), ColonneDeDemarrage.ligneDExemple());
    }

    /** Contrôle et rapproche sans rien écrire; le rapport n'est pas conservé. */
    @Journalise(ActeJournalise.SIMULER_UN_IMPORT_DE_DEMARRAGE)
    public RapportDeDemarrage simuler(ContexteAutorisation contexte, FichierDeDemarrage fichier) {
        exiger(contexte);
        List<RapportDeDemarrage.Ligne> lignes = controler(contexte, fichier).stream()
                .map(controlee -> RapportDeDemarrage.ligne(controlee, controlee.usager())).toList();
        return rapport(contexte, fichier, true, lignes);
    }

    /** Contrôle, rapproche, puis écrit en une transaction les fiches, les suivis et le rapport. */
    @Journalise(ActeJournalise.IMPORTER_LES_DONNEES_DE_DEMARRAGE)
    public RapportDeDemarrage executer(ContexteAutorisation contexte, FichierDeDemarrage fichier) {
        exiger(contexte);
        return ecriture.transaction().executer(() -> {
            Instant maintenant = calendrier.horlogeDe(contexte.etablissement()).instant();
            List<RapportDeDemarrage.Ligne> lignes = new ArrayList<>();
            for (LigneControlee controlee : controler(contexte, fichier)) {
                lignes.add(RapportDeDemarrage.ligne(controlee, appliquer(contexte, controlee, maintenant)));
            }
            RapportDeDemarrage rapport = rapport(contexte, fichier, false, lignes);
            ecriture.rapports().enregistrer(rapport);
            return rapport;
        });
    }

    @Journalise(ActeJournalise.CONSULTER_LES_RAPPORTS_DE_DEMARRAGE)
    public List<DepotRapportsDeDemarrage.Resume> rapports(ContexteAutorisation contexte) {
        exiger(contexte);
        return ecriture.rapports().recents(contexte, RAPPORTS_MONTRES);
    }

    @Journalise(ActeJournalise.CONSULTER_LES_RAPPORTS_DE_DEMARRAGE)
    public RapportDeDemarrage rapport(ContexteAutorisation contexte, UUID identifiant) {
        exiger(contexte);
        return ecriture.rapports().parIdentifiant(contexte, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.demarrage.rapport-introuvable",
                        "Aucun rapport d'import de démarrage ne porte cet identifiant."));
    }

    /** La fiche que la ligne désigne après écriture : créée, rapprochée, ou aucune. */
    private IdentifiantUsager appliquer(ContexteAutorisation contexte, LigneControlee controlee, Instant maintenant) {
        IdentifiantUsager usager = controlee.usager();
        if (controlee.issue() == IssueDeLigne.NOUVEL_USAGER) {
            Usager fiche = Usager.inscrire(contexte.etablissement(), controlee.identite(), SourceUsager.FICHIER,
                    maintenant, contexte.identifiantUtilisateur());
            registres.usagers().enregistrer(fiche);
            usager = fiche.identifiant();
        }
        if (controlee.suivi() == IssueDuSuivi.OUVERTURE) {
            LigneControlee.SuiviDemande demande = controlee.suiviDemande();
            registres.suivis().enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(usager, contexte.etablissement(),
                    demande.protocole(), demande.equipe()), maintenant,
                    contexte.identifiantUtilisateur()));
        }
        return usager;
    }

    private List<LigneControlee> controler(ContexteAutorisation contexte, FichierDeDemarrage fichier) {
        return new ControleDuDemarrage(connaissances(contexte), calendrier.aujourdHui(contexte.etablissement()))
                .controler(fichier);
    }

    private RapportDeDemarrage rapport(ContexteAutorisation contexte, FichierDeDemarrage fichier, boolean simulation,
                                       List<RapportDeDemarrage.Ligne> lignes) {
        return new RapportDeDemarrage(ecriture.identifiants().get(), contexte.etablissement(),
                contexte.identifiantUtilisateur(), calendrier.horlogeDe(contexte.etablissement()).instant(),
                fichier.nom(), fichier.empreinte(), simulation, lignes);
    }

    /** Ce que sait l'établissement de la personne qui importe, lu sous son contexte. */
    private ConnaissancesDuDemarrage connaissances(ContexteAutorisation contexte) {
        return new ConnaissancesDuDemarrage() {
            @Override
            public Optional<Usager> usager(NumeroAssuranceMaladie nam) {
                return registres.usagers().parNam(contexte, nam);
            }

            @Override
            public Optional<EpisodeSuivi> suiviOuvert(IdentifiantUsager usager) {
                return registres.suivis().episodeOuvertDe(contexte, usager);
            }

            @Override
            public boolean estArchive(IdentifiantUsager usager) {
                return registres.archives().estArchive(contexte.etablissement(), usager);
            }

            @Override
            public boolean telesuiviOffert() {
                return referentiels.telesuiviOffert().test(contexte);
            }

            @Override
            public boolean protocolePublie(String code, int version) {
                return referentiels.protocoles().version(contexte, code, version).isPresent();
            }

            @Override
            public boolean equipeActive(IdentifiantEquipe equipe) {
                return referentiels.organisation().equipe(contexte, equipe).filter(Equipe::estActive).isPresent();
            }
        };
    }

    private static void exiger(ContexteAutorisation contexte) {
        contexte.exigerPermission(IMPORTER, Role.ROLE_TS_ADMINISTRATION);
    }
}
