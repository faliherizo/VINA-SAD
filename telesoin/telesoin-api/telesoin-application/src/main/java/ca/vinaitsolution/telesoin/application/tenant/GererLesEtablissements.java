package ca.vinaitsolution.telesoin.application.tenant;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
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
    private final Clock horloge;

    public GererLesEtablissements(DepotEtablissements depot, Clock horloge) {
        this.depot = depot;
        this.horloge = horloge;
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

    public VueEtablissement inscrire(ContexteAutorisation contexte, Inscription demande) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);

        IdentifiantEtablissement identifiant = new IdentifiantEtablissement(demande.code());
        depot.parIdentifiant(identifiant).ifPresent(existant -> {
            throw new RegleMetierViolee(
                    "Le code « %s » est déjà inscrit au registre.".formatted(demande.code()));
        });

        Etablissement etablissement = demande.enPreparation()
                ? Etablissement.preparer(identifiant, demande.nom(), contexte.identifiantUtilisateur(), horloge.instant())
                : Etablissement.inscrire(identifiant, demande.nom(), contexte.identifiantUtilisateur(), horloge.instant());
        depot.enregistrer(etablissement);
        return versVue(etablissement);
    }

    public void suspendre(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        depot.enregistrer(charger(code).suspendre());
    }

    public void reactiver(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        depot.enregistrer(charger(code).reactiver());
    }

    public void mettreEnService(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        depot.enregistrer(charger(code).mettreEnService());
    }

    /** Fin du contrat : les sessions cessent; l'extraction (30 j) et la destruction (60 j) s'engagent. */
    public void engagerLaCloture(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        depot.enregistrer(charger(code).engagerLaCloture());
    }

    public void cloturer(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        depot.enregistrer(charger(code).cloturer());
    }

    public void renommer(ContexteAutorisation contexte, String code, String nouveauNom) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        depot.enregistrer(charger(code).renommer(nouveauNom));
    }

    private Etablissement charger(String code) {
        return depot.parIdentifiant(new IdentifiantEtablissement(code))
                .orElseThrow(() -> new RegleMetierViolee(
                        "Aucun établissement inscrit sous le code « %s ».".formatted(code)));
    }

    private static VueEtablissement versVue(Etablissement etablissement) {
        return new VueEtablissement(etablissement.identifiant().code(), etablissement.nom(),
                etablissement.actif(), etablissement.inscritA(), etablissement.inscritPar(),
                etablissement.etat().name());
    }
}
