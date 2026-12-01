package ca.vinaitsolution.telesoin.application.tenant;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.CompteurDeLicences;
import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * DYN-SA-01, DYN-SA-08 — l'exploitation tient le contrat de chaque établissement : lot, durée et
 * options, région d'hébergement, plafond de licences et suivi de leur consommation.
 *
 * <p>La région se choisit parmi celles que la plateforme sait offrir, toutes au Canada (Contrat
 * 10.23.04) : une région hors liste n'est pas une faute de frappe, c'est un hébergement non autorisé.
 */
public class GererLesContrats {

    private final DepotEtablissements etablissements;
    private final DepotContrats contrats;
    private final CompteurDeLicences compteur;
    private final List<String> regionsAutorisees;

    public GererLesContrats(DepotEtablissements etablissements, DepotContrats contrats, CompteurDeLicences compteur,
                            List<String> regionsAutorisees) {
        this.etablissements = etablissements;
        this.contrats = contrats;
        this.compteur = compteur;
        this.regionsAutorisees = List.copyOf(regionsAutorisees);
    }

    /** Ce que l'exploitation saisit; les options exercées se comptent à part. */
    public record Saisie(String lot, LocalDate debut, LocalDate fin, int optionsPrevues, Integer plafondDeLicences,
                         int seuilDAlerte, String regionDHebergement) {
    }

    /**
     * @param contrat {@code null} tant qu'aucun contrat n'est saisi
     */
    public record VueContrat(String code, Saisie contrat, int optionsExercees, LocalDate finEffective,
                             ContratDeLicence.EtatDesLicences licences, List<String> regionsAutorisees) {
    }

    public VueContrat consulter(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = inscrit(code);
        return vue(etablissement, contrats.de(etablissement));
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT)
    public VueContrat definir(ContexteAutorisation contexte, @EtablissementVise String code, Saisie saisie) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = inscrit(code);
        if (!regionsAutorisees.contains(saisie.regionDHebergement())) {
            throw new RegleMetierViolee("refus.application.tenant.region-hebergement-non-autorisee-choisissez-parmi-contrat",
                    "Région d'hébergement non autorisée : choisissez parmi {{regionsAutorisees}} (Contrat 10.23.04).",
                    ParametreDeRefus.texte("regionsAutorisees", String.valueOf(regionsAutorisees)));
        }
        int exercees = contrats.de(etablissement).map(ContratDeLicence::optionsExercees).orElse(0);
        ContratDeLicence contrat = new ContratDeLicence(etablissement, saisie.lot(), saisie.debut(), saisie.fin(),
                saisie.optionsPrevues(), exercees, saisie.plafondDeLicences(), saisie.seuilDAlerte(),
                saisie.regionDHebergement());
        contrats.enregistrer(contrat);
        return vue(etablissement, Optional.of(contrat));
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT)
    public VueContrat exercerUneOption(ContexteAutorisation contexte, @EtablissementVise String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = inscrit(code);
        ContratDeLicence prolonge = contrats.de(etablissement)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.tenant.aucun-contrat-saisi",
                        "Aucun contrat saisi pour « {{code}} ».",
                        ParametreDeRefus.texte("code", String.valueOf(code))))
                .exercerUneOption();
        contrats.enregistrer(prolonge);
        return vue(etablissement, Optional.of(prolonge));
    }

    private VueContrat vue(IdentifiantEtablissement etablissement, Optional<ContratDeLicence> contrat) {
        long consommees = compteur.consommees(etablissement);
        return contrat.map(c -> new VueContrat(etablissement.code(), new Saisie(c.lot(), c.debut(), c.fin(),
                        c.optionsPrevues(), c.plafondDeLicences(), c.seuilDAlerte(), c.regionDHebergement()),
                        c.optionsExercees(), c.finEffective(), c.etatDesLicences(consommees), regionsAutorisees))
                .orElse(new VueContrat(etablissement.code(), null, 0, null,
                        new ContratDeLicence.EtatDesLicences(consommees, null, false, false), regionsAutorisees));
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
