package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.CommandeAcces;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.CommandeNomination;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePartenairesDuPlan;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import ca.vinaitsolution.telesoin.domain.partenaire.EtatDeLAccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.InscriptionAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.PlanDecrit;
import ca.vinaitsolution.telesoin.domain.partenaire.PorteeDeLaLecture;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.RenseignementDuDossier;
import ca.vinaitsolution.telesoin.domain.partenaire.RetraitAuPlan;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

/**
 * Les partenaires externes nommés au plan d'un usager, et leur accès sécurisé en lecture seule (addenda 1, Q18;
 * critères 4.2 et 8.2; ADR-0178), du côté de l'établissement.
 *
 * <p>Seul un plan dont le type est <em>intersectoriel</em> — attribut du référentiel des types de plan, que
 * l'établissement règle (PSI semé ainsi) — nomme des partenaires : le code ne connaît aucun type par son code. Nommer
 * documente le plan; ouvrir le plan au portail est un second geste, borné par une date de fin, que les règles du
 * type du partenaire doivent permettre (ADR-0141) et que l'usager doit admettre (ADR-0028). Tout s'inscrit en ajout
 * seul; un retrait s'ajoute, motivé.
 *
 * <p>Les droits sont ceux des plans : lire les partenaires d'un plan suit la consultation du plan, les nommer et
 * ouvrir l'accès suivent sa rédaction — le port {@link PlansPourLesPartenaires} les vérifie dans le module des plans.
 */
public class PartagerLesPlans {

    private final AccesAuxPartenaires acces;
    private final DepotPlansPartages depot;
    private final PlansPourLesPartenaires plans;
    private final RedactionDesPlansPartages redaction;

    public PartagerLesPlans(SourcesDesPartenaires sources, DepotPlansPartages depot, PlansPourLesPartenaires plans) {
        this.acces = new AccesAuxPartenaires(sources);
        this.depot = depot;
        this.plans = plans;
        this.redaction = new RedactionDesPlansPartages(acces, depot);
    }

    @Journalise(ActeJournalise.CONSULTER_LES_PARTENAIRES_D_UN_PLAN)
    public VuePartenairesDuPlan duPlan(ContexteAutorisation contexte, IdentifiantUsager usager, String plan) {
        return redaction.vue(contexte, plans.aConsulter(contexte, usager, cleDuPlan(plan))
                .orElseThrow(PartagerLesPlans::planIntrouvable));
    }

    @Journalise(ActeJournalise.NOMMER_UN_PARTENAIRE_AU_PLAN)
    public VuePartenairesDuPlan nommer(ContexteAutorisation contexte, IdentifiantUsager usager, String plan,
                                       CommandeNomination commande) {
        PlanDecrit decrit = planAGerer(contexte, usager, plan);
        Partenaire partenaire = acces.partenaire(contexte, commande.partenaire());
        if (!partenaire.estActif()) {
            throw new RegleMetierViolee("refus.application.partenaire.partenaire-inactif-ne-se-nomme-pas-au-plan",
                    "Ce partenaire n'est pas actif au répertoire : il ne se nomme pas au plan.");
        }
        PartenaireAuPlan.Engagement engagement = new PartenaireAuPlan.Engagement(partenaire.identifiant(),
                commande.role(), Optional.ofNullable(commande.personneRessource()));
        engagement.personneRessource().ifPresent(compte -> exigerRattache(contexte, partenaire, compte));
        boolean dejaNomme = depot.nominationsDuPlan(contexte, decrit.plan()).stream()
                .anyMatch(nomination -> nomination.estActive()
                        && nomination.partenaire().equals(partenaire.identifiant()));
        if (dejaNomme) {
            throw new RegleMetierViolee("refus.application.partenaire.partenaire-deja-nomme-au-plan",
                    "Ce partenaire est déjà nommé au plan : retirez-le d'abord pour changer son rôle.");
        }
        depot.nommer(new PartenaireAuPlan(acces.nouvelIdentifiant(), contexte.etablissement(),
                new PlanVise(decrit.plan(), usager), engagement, inscription(contexte), Optional.empty()));
        return redaction.vue(contexte, decrit);
    }

    /** Retire le partenaire du plan, et avec lui chaque accès encore ouvert, pour le même motif. */
    @Journalise(ActeJournalise.RETIRER_UN_PARTENAIRE_DU_PLAN)
    public VuePartenairesDuPlan retirerLaNomination(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                    String plan, String nomination, String motif) {
        PlanDecrit decrit = planAGerer(contexte, usager, plan);
        PartenaireAuPlan trouvee = nominationDuPlan(contexte, decrit, nomination);
        RetraitAuPlan retrait = retrait(contexte, motif);
        depot.retirer(trouvee.retirer(retrait));
        depot.accesDuPlan(contexte, decrit.plan()).stream()
                .filter(ouvert -> ouvert.nomination().equals(trouvee.identifiant()) && ouvert.estActif())
                .forEach(ouvert -> depot.retirer(ouvert.retirer(retrait)));
        return redaction.vue(contexte, decrit);
    }

    @Journalise(ActeJournalise.OUVRIR_UN_PLAN_A_UN_PARTENAIRE)
    public VuePartenairesDuPlan accorder(ContexteAutorisation contexte, IdentifiantUsager usager, String plan,
                                         String nomination, CommandeAcces commande) {
        PlanDecrit decrit = planAGerer(contexte, usager, plan);
        PartenaireAuPlan trouvee = nominationDuPlan(contexte, decrit, nomination);
        acces.exigerLePartage(contexte, usager);
        PorteeDeLaLecture portee = portee(commande.portee());
        ReglesDuTypeDePartenaire regles = reglesDuPartenaire(contexte, trouvee.partenaire());
        if (!regles.ouvre(FonctionDuPortail.PLANS_PARTAGES)) {
            throw new RegleMetierViolee("refus.application.partenaire.type-du-partenaire-sans-lecture-des-plans",
                    "Le type de ce partenaire n'ouvre pas la lecture des plans au portail : l'administration le "
                    + "règle aux règles par type de prestataire.");
        }
        if (portee == PorteeDeLaLecture.PLAN_COMPLET && !regles.montre(RenseignementDuDossier.PLAN_COMPLET)) {
            throw new RegleMetierViolee("refus.application.partenaire.plan-complet-non-montre-au-type",
                    "Le type de ce partenaire ne lit que les éléments qui le concernent : la portée « plan complet » "
                    + "ne lui est pas permise.");
        }
        boolean dejaOuvert = depot.accesDuPlan(contexte, decrit.plan()).stream()
                .anyMatch(ouvert -> ouvert.nomination().equals(trouvee.identifiant())
                        && ouvert.etatAu(acces.aujourdhui(contexte)) == EtatDeLAccesAuPlan.EN_VIGUEUR);
        if (dejaOuvert) {
            throw new RegleMetierViolee("refus.application.partenaire.acces-au-plan-deja-en-vigueur",
                    "Ce partenaire a déjà un accès en vigueur à ce plan : retirez-le avant d'en accorder un autre.");
        }
        depot.accorder(AccesAuPlan.accorder(acces.nouvelIdentifiant(), trouvee,
                new AccesAuPlan.Lecture(portee, commande.jusquAu()), inscription(contexte),
                acces.aujourdhui(contexte)));
        return redaction.vue(contexte, decrit);
    }

    @Journalise(ActeJournalise.RETIRER_L_ACCES_D_UN_PARTENAIRE_AU_PLAN)
    public VuePartenairesDuPlan retirerLAcces(ContexteAutorisation contexte, IdentifiantUsager usager, String plan,
                                              String accesAuPlan, String motif) {
        PlanDecrit decrit = planAGerer(contexte, usager, plan);
        AccesAuPlan trouve = depot.acces(contexte, AccesAuxPartenaires.cle(accesAuPlan, "Accès"))
                .filter(candidat -> candidat.vise().plan().equals(decrit.plan()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.acces-au-plan-introuvable",
                        "Accès au plan introuvable."));
        depot.retirer(trouve.retirer(retrait(contexte, motif)));
        return redaction.vue(contexte, decrit);
    }

    /** Le plan, si la personne peut le rédiger et que son type nomme des partenaires. */
    private PlanDecrit planAGerer(ContexteAutorisation contexte, IdentifiantUsager usager, String plan) {
        PlanDecrit decrit = plans.aGerer(contexte, usager, cleDuPlan(plan))
                .orElseThrow(PartagerLesPlans::planIntrouvable);
        if (!decrit.admetDesPartenaires()) {
            throw new RegleMetierViolee("refus.application.partenaire.type-de-plan-sans-partenaires",
                    "Un {{type}} n'engage pas de partenaire hors de l'établissement : seul un type de plan "
                    + "intersectoriel (le PSI, par exemple) en nomme.", ParametreDeRefus.texte("type", decrit.type()));
        }
        return decrit;
    }

    private PartenaireAuPlan nominationDuPlan(ContexteAutorisation contexte, PlanDecrit plan, String nomination) {
        return depot.nomination(contexte, AccesAuxPartenaires.cle(nomination, "Nomination"))
                .filter(trouvee -> trouvee.vise().plan().equals(plan.plan()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.partenaire-au-plan-introuvable",
                        "Partenaire introuvable à ce plan."));
    }

    private ReglesDuTypeDePartenaire reglesDuPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        return acces.sources().partenaires().partenaire(contexte, partenaire)
                .map(trouve -> acces.reglesDe(contexte, trouve.fiche().type()))
                .orElseGet(ReglesDuTypeDePartenaire::fermees);
    }

    private void exigerRattache(ContexteAutorisation contexte, Partenaire partenaire, String compte) {
        boolean rattache = acces.sources().partenaires().comptes(contexte, partenaire.identifiant()).stream()
                .anyMatch(rattachement -> rattachement.estActif() && rattachement.compte().equalsIgnoreCase(compte));
        if (!rattache) {
            throw new RegleMetierViolee("refus.application.partenaire.personne-ressource-non-rattachee",
                    "La personne-ressource est un compte rattaché à ce partenaire : choisissez-la parmi ses comptes.");
        }
    }

    private static PorteeDeLaLecture portee(String code) {
        return Arrays.stream(PorteeDeLaLecture.values()).filter(portee -> portee.name().equals(code)).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.application.partenaire.portee-de-lecture-inconnue",
                        "Choisissez la portée de l'accès : les éléments qui le concernent, ou le plan complet."));
    }

    private InscriptionAuPlan inscription(ContexteAutorisation contexte) {
        return new InscriptionAuPlan(contexte.identifiantUtilisateur(), acces.maintenant(contexte));
    }

    private RetraitAuPlan retrait(ContexteAutorisation contexte, String motif) {
        return new RetraitAuPlan(contexte.identifiantUtilisateur(), acces.maintenant(contexte), motif);
    }

    private static UUID cleDuPlan(String plan) {
        try {
            return UUID.fromString(plan);
        } catch (IllegalArgumentException | NullPointerException malForme) {
            throw planIntrouvable();
        }
    }

    private static RessourceIntrouvable planIntrouvable() {
        return new RessourceIntrouvable("refus.application.partenaire.plan-introuvable-pour-cet-usager",
                "Plan introuvable pour cet usager.");
    }
}
