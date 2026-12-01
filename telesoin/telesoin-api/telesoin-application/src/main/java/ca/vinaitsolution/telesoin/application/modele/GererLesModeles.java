package ca.vinaitsolution.telesoin.application.modele;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModeles;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModeleDeParametrage.ParametreDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.ModeleDeParametrage.RoleDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.ModeleDeParametrage.ValeurDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.ModeleDeParametrage;
import ca.vinaitsolution.telesoin.domain.plateforme.ParametresDuModule;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Issue;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Ligne;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication;
import ca.vinaitsolution.telesoin.domain.plateforme.VoletDeModele;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.SaisieDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * US-106 (DYN-06, ADR-0009) — l'exploitation capture le paramétrage d'un établissement comme modèle,
 * et l'applique à un autre.
 *
 * <p>L'application est idempotente, par type et code : ce qui manque s'ajoute, ce qui existe reste —
 * l'établissement a pu le faire évoluer —, sauf si l'on demande d'aligner. Un élément refusé
 * (permission inconnue, valeur hors bornes) ne bloque pas les autres : il figure au rapport, avec
 * sa raison.
 */
public class GererLesModeles {

    private static final String REFERENTIELS = "référentiel";
    private static final String ROLES = "rôle";
    private static final String PARAMETRES = "paramètre";

    private final DepotModeles modeles;
    private final DepotEtablissements etablissements;
    private final CiblesDesModeles cibles;
    private final Clock horloge;

    public GererLesModeles(DepotModeles modeles, DepotEtablissements etablissements, CiblesDesModeles cibles,
                           Clock horloge) {
        this.modeles = modeles;
        this.etablissements = etablissements;
        this.cibles = cibles;
        this.horloge = horloge;
    }

    public List<ModeleDeParametrage> lister(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return modeles.tous();
    }

    public List<RapportDApplication> rapportsDe(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return modeles.rapportsDe(inscrit(code));
    }

    /**
     * Capture les valeurs actives, les rôles personnalisés actifs, les paramètres fixés, les
     * formulaires publiés et les cycles de vie configurés.
     */
    @Journalise(ActeJournalise.APPLIQUER_UN_MODELE)
    public ModeleDeParametrage capturer(ContexteAutorisation contexte, String code, String libelle, String depuis) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement source = inscrit(depuis);
        ModeleDeParametrage modele = new ModeleDeParametrage(code, libelle, valeursDe(source), rolesDe(source),
                parametresDe(source), cibles.formulaires().capturer(source), cibles.cycles().capturer(source),
                contexte.identifiantUtilisateur(), horloge.instant());
        modeles.enregistrer(modele);
        return modele;
    }

    @Journalise(ActeJournalise.APPLIQUER_UN_MODELE)
    public RapportDApplication appliquer(ContexteAutorisation contexte, @EtablissementVise String code, String modele, boolean aligner) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement cible = inscrit(code);
        ModeleDeParametrage applique = modeles.parCode(modele)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.modele.aucun-modele",
                        "Aucun modèle « {{modele}} ».",
                        ParametreDeRefus.texte("modele", String.valueOf(modele))));
        List<Ligne> lignes = new ArrayList<>();
        applique.valeurs().forEach(valeur -> lignes.add(appliquerValeur(cible, valeur, aligner)));
        SignatureDeVersion signature = cibles.roles().signature(contexte);
        applique.roles().forEach(role -> lignes.add(appliquerRole(cible, role, aligner, signature)));
        applique.parametres().forEach(parametre -> lignes.add(appliquerParametre(contexte, cible, parametre, aligner)));
        VoletDeModele.Application circonstances = new VoletDeModele.Application(aligner, contexte.identifiantUtilisateur());
        applique.cycles().forEach(cycle -> lignes.add(cibles.cycles().appliquer(cible, cycle, circonstances)));
        applique.formulaires().forEach(formulaire ->
                lignes.add(cibles.formulaires().appliquer(cible, formulaire, circonstances)));
        RapportDApplication rapport = new RapportDApplication(cible, modele, aligner, contexte.identifiantUtilisateur(),
                horloge.instant(), lignes);
        modeles.conserver(rapport);
        return rapport;
    }

    private Ligne appliquerValeur(IdentifiantEtablissement cible, ValeurDeModele valeur, boolean aligner) {
        String element = valeur.type() + " · " + valeur.code();
        try {
            TypeDeReferentiel type = cibles.referentiels().catalogue().type(valeur.type());
            if (type.parent().isPresent()) {
                return new Ligne(REFERENTIELS, element, Issue.REFUSE, "les listes dépendantes ne se propagent pas par modèle");
            }
            Referentiel referentiel = cibles.referentiels().charger(cible, valeur.type());
            SaisieDeValeur saisie = new SaisieDeValeur(valeur.code(),
                    new Libelles(valeur.libelleFrancais(), valeur.libelleAnglais()), valeur.attributs(), null, null);
            Optional<ValeurDeReferentiel> existante = referentiel.parCode(valeur.code());
            if (existante.isEmpty()) {
                cibles.referentiels().enregistrer(referentiel.ajouter(
                        new IdentifiantValeur(cibles.referentiels().nouvelIdentifiant()), saisie, Optional.empty()));
                return new Ligne(REFERENTIELS, element, Issue.AJOUTE, "");
            }
            if (!aligner) {
                return new Ligne(REFERENTIELS, element, Issue.DEJA_PRESENT, "");
            }
            cibles.referentiels().enregistrer(referentiel.modifier(existante.get().id(), saisie, Optional.empty()));
            return new Ligne(REFERENTIELS, element, Issue.ALIGNE, "");
        } catch (RegleMetierViolee | RessourceIntrouvable refus) {
            return new Ligne(REFERENTIELS, element, Issue.REFUSE, refus.getMessage());
        }
    }

    private Ligne appliquerRole(IdentifiantEtablissement cible, RoleDeModele role, boolean aligner,
                                SignatureDeVersion signature) {
        try {
            RolesDEtablissement roles = cibles.roles().charger(cible);
            Optional<RoleDEtablissement> existant = roles.roles().stream()
                    .filter(candidat -> candidat.code().equals(role.code())).findFirst();
            if (existant.isEmpty()) {
                cibles.roles().enregistrer(roles.creer(new IdentifiantRole(cibles.roles().nouvelIdentifiant()),
                        role.code(), role.libelle(), role.permissions(), cibles.permissions()), signature);
                return new Ligne(ROLES, role.code(), Issue.AJOUTE, "");
            }
            if (!aligner || existant.get().estDeDepart()) {
                return new Ligne(ROLES, role.code(), Issue.DEJA_PRESENT, "");
            }
            cibles.roles().enregistrer(roles.modifier(existant.get().id(), role.libelle(), role.permissions(),
                    cibles.permissions()), signature);
            return new Ligne(ROLES, role.code(), Issue.ALIGNE, "");
        } catch (RegleMetierViolee refus) {
            return new Ligne(ROLES, role.code(), Issue.REFUSE, refus.getMessage());
        }
    }

    private Ligne appliquerParametre(ContexteAutorisation contexte, IdentifiantEtablissement cible,
                                     ParametreDeModele parametre, boolean aligner) {
        String element = parametre.module() + " · " + parametre.cle();
        try {
            ParametresDuModule courants = cibles.parametres().charger(cible, parametre.module());
            boolean dejaFixe = courants.historique().stream().anyMatch(valeur -> valeur.cle().equals(parametre.cle()));
            String enVigueur = courants.enVigueurLe(cibles.parametres().aujourdHui(cible)).valeur(parametre.cle()).orElse(null);
            if (parametre.valeur().equals(enVigueur) || (dejaFixe && !aligner)) {
                return new Ligne(PARAMETRES, element, Issue.DEJA_PRESENT, "");
            }
            cibles.depotParametres().ajouter(cible, courants.fixer(parametre.cle(), parametre.valeur(), null,
                    cibles.parametres().aujourdHui(cible), contexte.identifiantUtilisateur(),
                    cibles.parametres().maintenant()));
            return new Ligne(PARAMETRES, element, dejaFixe ? Issue.ALIGNE : Issue.AJOUTE, "");
        } catch (RegleMetierViolee | RessourceIntrouvable refus) {
            return new Ligne(PARAMETRES, element, Issue.REFUSE, refus.getMessage());
        }
    }

    private List<ValeurDeModele> valeursDe(IdentifiantEtablissement source) {
        List<ValeurDeModele> valeurs = new ArrayList<>();
        for (TypeDeReferentiel type : cibles.referentiels().catalogue().types(module -> true)) {
            if (type.parent().isPresent()) {
                continue;
            }
            cibles.referentiels().charger(source, type.cle()).proposees(Optional.empty()).forEach(valeur ->
                    valeurs.add(new ValeurDeModele(type.cle(), valeur.code(), valeur.libelles().francais(),
                            valeur.libelles().anglais(), Map.copyOf(valeur.attributs()))));
        }
        return valeurs;
    }

    private List<RoleDeModele> rolesDe(IdentifiantEtablissement source) {
        return cibles.roles().charger(source).roles().stream()
                .filter(role -> !role.estDeDepart() && role.actif())
                .map(role -> new RoleDeModele(role.code(), role.libelle(), role.permissions()))
                .toList();
    }

    private List<ParametreDeModele> parametresDe(IdentifiantEtablissement source) {
        List<ParametreDeModele> parametres = new ArrayList<>();
        for (DescripteurDeModule module : cibles.parametres().modulesParametres()) {
            ParametresDuModule courants = cibles.parametres().charger(source, module.cle().valeur());
            Map<String, String> enVigueur = courants.enVigueurLe(cibles.parametres().aujourdHui(source)).valeurs();
            courants.schema().champs().forEach(champ -> {
                String valeur = enVigueur.get(champ.cle());
                if (valeur != null && !valeur.equals(champ.defaut())) {
                    parametres.add(new ParametreDeModele(module.cle().valeur(), champ.cle(), valeur));
                }
            });
        }
        return parametres;
    }

    private IdentifiantEtablissement inscrit(String code) {
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(etablissement).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.modele.aucun-etablissement-inscrit-sous-code",
                    "Aucun établissement inscrit sous le code « {{code}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return etablissement;
    }
}
