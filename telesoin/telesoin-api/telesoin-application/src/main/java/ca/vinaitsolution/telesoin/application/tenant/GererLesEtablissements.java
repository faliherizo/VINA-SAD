package ca.vinaitsolution.telesoin.application.tenant;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.donnees.DepotFinsDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.FinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.RemiseDeFinDeContratManquante;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Instant;
import java.util.List;

/**
 * Registre des établissements : le seul cas d'utilisation qui traverse les locataires.
 *
 * <p>Il est délibérément <strong>étroit</strong>. Il inscrit un établissement, le suspend, le
 * réactive, le renomme — et rien d'autre. Il ne lit aucun dossier, aucune mesure, aucun message.
 * C'est ce qui permet de le laisser franchir la cloison sans que cela affaiblisse celle-ci : il n'y
 * a rien à voir de l'autre côté qui le concerne.
 *
 * <p>Chaque méthode réexige le rôle. Ce n'est pas une redondance avec la chaîne de sécurité HTTP :
 * la porte de transport protège une adresse, la règle protège un geste — et c'est la règle qui
 * s'applique encore si l'on appelle le cas d'utilisation depuis un ordonnanceur, un essai, ou un
 * futur point d'entrée qu'on n'a pas encore écrit.
 */
public class GererLesEtablissements {

    private final DepotEtablissements depot;
    private final DepotFinsDeContrat finsDeContrat;
    private final DepotContrats contrats;
    private final CalendrierDesEtablissements calendrier;
    private final ParametrageDeBaseALInscription parametrageDeBase;

    /**
     * @param calendrier l'heure de chaque établissement : l'échéance de l'extraction est une date de
     *                   son calendrier (FONC-S05, DYN-05)
     */
    public GererLesEtablissements(DepotEtablissements depot, DepotFinsDeContrat finsDeContrat,
                                  DepotContrats contrats, CalendrierDesEtablissements calendrier) {
        this(depot, finsDeContrat, contrats, calendrier, ParametrageDeBaseALInscription.AUCUN);
    }

    /**
     * @param parametrageDeBase ce que les modules posent dans l'établissement inscrit (US-627, ADR-0237)
     */
    public GererLesEtablissements(DepotEtablissements depot, DepotFinsDeContrat finsDeContrat,
                                  DepotContrats contrats, CalendrierDesEtablissements calendrier,
                                  ParametrageDeBaseALInscription parametrageDeBase) {
        this.depot = depot;
        this.finsDeContrat = finsDeContrat;
        this.contrats = contrats;
        this.calendrier = calendrier;
        this.parametrageDeBase = parametrageDeBase;
    }

    /** @param etat état du cycle de vie (DYN-SA-02); {@code actif} en est la lecture « ouvre des sessions » */
    public record VueEtablissement(String code, String nom, boolean actif, Instant inscritA,
                                   String inscritPar, String etat) {
    }

    /** @param enPreparation inscrit fermé aux sessions, le temps que l'exploitation le configure */
    public record Inscription(String code, String nom, boolean enPreparation) {

        public Inscription(String code, String nom) {
            this(code, nom, false);
        }
    }

    public List<VueEtablissement> lister(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return depot.tous().stream().map(GererLesEtablissements::versVue).toList();
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT)
    public VueEtablissement inscrire(ContexteAutorisation contexte, Inscription demande) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);

        IdentifiantEtablissement identifiant = new IdentifiantEtablissement(demande.code());
        depot.parIdentifiant(identifiant).ifPresent(existant -> {
            throw new RegleMetierViolee("refus.application.tenant.code-deja-inscrit-registre",
                    "Le code « {{demande}} » est déjà inscrit au registre.",
                    ParametreDeRefus.texte("demande", String.valueOf(demande.code())));
        });

        // Un instant n'a pas de fuseau : lu à l'horloge de l'établissement, c'est celui de la plateforme.
        Instant maintenant = calendrier.horlogeDe(identifiant).instant();
        Etablissement etablissement = demande.enPreparation()
                ? Etablissement.preparer(identifiant, demande.nom(), contexte.identifiantUtilisateur(), maintenant)
                : Etablissement.inscrire(identifiant, demande.nom(), contexte.identifiantUtilisateur(), maintenant);
        depot.enregistrer(etablissement);
        parametrageDeBase.poser(identifiant);
        return versVue(etablissement);
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT)
    public void suspendre(ContexteAutorisation contexte, @EtablissementVise String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        depot.enregistrer(charger(code).suspendre());
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT)
    public void reactiver(ContexteAutorisation contexte, @EtablissementVise String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        depot.enregistrer(charger(code).reactiver());
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT)
    public void mettreEnService(ContexteAutorisation contexte, @EtablissementVise String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        depot.enregistrer(charger(code).mettreEnService());
    }

    /**
     * Fin du contrat : les sessions cessent; l'extraction (30 j) et la destruction (60 j) s'engagent.
     *
     * <p>L'échéance de l'extraction est fixée ici, au moment où la fin devient un fait, et non
     * recalculée à chaque lecture : modifier le contrat ensuite ne déplace pas un délai déjà dû.
     *
     * <p>L'échéance s'inscrit avant le changement d'état : si le second échouait, un nouvel
     * engagement reste possible et garde la première échéance (le registre n'écrase rien); dans
     * l'ordre inverse, un établissement en clôture sans échéance ne pourrait plus jamais être clôturé.
     */
    @Journalise(ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT)
    public void engagerLaCloture(ContexteAutorisation contexte, @EtablissementVise String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        Etablissement enCloture = charger(code).engagerLaCloture();
        finsDeContrat.enregistrer(FinDeContrat.engager(enCloture.identifiant(), contexte.identifiantUtilisateur(),
                contrats.de(enCloture.identifiant()).map(ContratDeLicence::finEffective),
                calendrier.horlogeDe(enCloture.identifiant())));
        depot.enregistrer(enCloture);
    }

    /**
     * Clôture définitive, refusée tant que le paquet de fin de contrat n'a pas été remis.
     *
     * <p>Sans dérogation : le Contrat 10.06 fait de la remise une obligation du fournisseur, et non
     * une faculté de l'organisme; la clôture est sans retour, et la destruction qui la suit rendrait
     * l'extraction impossible. Un organisme qui ne veut pas de ses données ne bloque rien pour
     * autant : c'est la remise qui est exigée, non l'accusé de réception.
     */
    @Journalise(ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT)
    public void cloturer(ContexteAutorisation contexte, @EtablissementVise String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        Etablissement cloture = charger(code).cloturer();
        finsDeContrat.de(cloture.identifiant()).orElseThrow(RemiseDeFinDeContratManquante::new)
                .exigerLaRemise();
        depot.enregistrer(cloture);
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT)
    public void renommer(ContexteAutorisation contexte, @EtablissementVise String code, String nouveauNom) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        depot.enregistrer(charger(code).renommer(nouveauNom));
    }

    private Etablissement charger(String code) {
        return depot.parIdentifiant(new IdentifiantEtablissement(code))
                .orElseThrow(() -> new RegleMetierViolee("refus.application.tenant.aucun-etablissement-inscrit-sous-code",
                        "Aucun établissement inscrit sous le code « {{code}} ».",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
    }

    private static VueEtablissement versVue(Etablissement etablissement) {
        return new VueEtablissement(etablissement.identifiant().code(), etablissement.nom(),
                etablissement.actif(), etablissement.inscritA(), etablissement.inscritPar(),
                etablissement.etat().name());
    }
}
