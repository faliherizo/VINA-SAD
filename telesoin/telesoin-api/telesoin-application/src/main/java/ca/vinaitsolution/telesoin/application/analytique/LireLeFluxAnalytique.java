package ca.vinaitsolution.telesoin.application.analytique;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.analytique.AccesParCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteAnalytiqueInvalide;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Duration;
import java.util.List;
import java.util.Set;

/**
 * Le flux OData des vues analytiques (critère 11.3, ADR-0098) : ce qu'un outil de BI (Power BI, Excel) lit avec un
 * compte de lecture, par HTTP plutôt que par une connexion directe à la base.
 *
 * <p>Authentifié par la base elle-même : le flux ouvre la connexion sous le compte, avec ses identifiants, et la base
 * vérifie le mot de passe et cloisonne. Il n'ajoute que trois choses : le frein aux essais de mots de passe,
 * l'activation du flux par l'établissement, et le journal de chaque lecture.
 */
public class LireLeFluxAnalytique {

    private final AccesParCompteDeLecture acces;
    private final LecteurAnalytique lecteur;
    private final ActivationsAnalytiques activations;
    private final TentativesDuFlux tentatives;

    public LireLeFluxAnalytique(AccesParCompteDeLecture acces, LecteurAnalytique lecteur,
                                ActivationsAnalytiques activations, TentativesDuFlux tentatives) {
        this.acces = acces;
        this.lecteur = lecteur;
        this.activations = activations;
        this.tentatives = tentatives;
    }

    /** Un compte de lecture que la base a reconnu, et le contexte sous lequel ses lectures sont journalisées. */
    public record CompteAuthentifie(NomDeCompteDeLecture nom, MotDePasseDeLecture motDePasse,
                                    ContexteAutorisation contexte) {
    }

    /** Identifiants refusés, sans dire lequel des deux, ni si le compte existe. */
    public static class LectureRefusee extends RuntimeException {
        public LectureRefusee() {
            super("Identifiants de lecture refusés.");
        }
    }

    /** Trop d'échecs récents pour ce compte. */
    public static class FluxFreine extends RuntimeException {
        private final transient Duration attente;

        public FluxFreine(Duration attente) {
            super("Trop de tentatives. Patientez quelques minutes avant de réessayer.");
            this.attente = attente;
        }

        public Duration attente() {
            return attente;
        }
    }

    public CompteAuthentifie authentifier(String nom, String motDePasse) {
        NomDeCompteDeLecture compte;
        MotDePasseDeLecture secret;
        try {
            compte = new NomDeCompteDeLecture(nom);
            secret = new MotDePasseDeLecture(motDePasse);
        } catch (RequeteAnalytiqueInvalide malForme) {
            throw new LectureRefusee();
        }
        tentatives.attente(compte.valeur()).ifPresent(attente -> {
            throw new FluxFreine(attente);
        });
        IdentifiantEtablissement etablissement = acces.authentifier(compte, secret).orElseGet(() -> {
            tentatives.echec(compte.valeur());
            throw new LectureRefusee();
        });
        tentatives.reussite(compte.valeur());
        activations.de(etablissement).exigerLeFluxOData();
        return new CompteAuthentifie(compte, secret,
                new ContexteAutorisation(compte.valeur(), etablissement, Set.of(), Set.of()));
    }

    /** Le dictionnaire des vues, pour le document de service et les métadonnées. Aucune donnée n'y est lue. */
    public CatalogueAnalytique catalogue(CompteAuthentifie compte) {
        return lecteur.catalogue();
    }

    /**
     * Une page d'un ensemble : toutes ses colonnes, ou celles de {@code selection}. Lue sous le compte de lecture, non
     * sous l'application.
     */
    @Journalise(ActeJournalise.LIRE_LE_FLUX_ANALYTIQUE)
    public ResultatAnalytique lire(ContexteAutorisation contexte, CompteAuthentifie compte, String ensemble,
                                   List<String> selection, PageDeLecture page) {
        if (!compte.contexte().equals(contexte)) {
            throw new AccesRefuse("refus.application.analytique.lecture-fait-sous-contexte-compte-authentifie",
                    "La lecture se fait sous le contexte du compte authentifié.");
        }
        CatalogueAnalytique catalogue = lecteur.catalogue();
        RequeteAnalytique requete = selection.isEmpty() ? catalogue.toutes(ensemble)
                : catalogue.valider(new DefinitionDeRapport(ensemble, selection, List.of(), false));
        return acces.lire(compte.nom(), compte.motDePasse(), requete, page);
    }
}
