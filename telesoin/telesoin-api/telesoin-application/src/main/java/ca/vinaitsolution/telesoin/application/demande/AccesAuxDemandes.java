package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.demande.CycleDeVieDesDemandes;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce que partagent les cas d'utilisation des demandes : les permissions, la lecture d'une demande
 * <em>dans la portée</em> de la personne, l'horodatage d'un geste.
 *
 * <p>Portée d'équipe partout (FONC-T01) : une demande se lit et se traite par les membres de son équipe
 * quand le rôle de la personne est limité à ses équipes. Une adresse saisie à la main ne doit pas ouvrir
 * une demande que la file a cachée — la demande est alors « introuvable » plutôt que « refusée », pour ne
 * pas confirmer son existence.
 */
final class AccesAuxDemandes {

    static final String CONSULTER = "demandes.demandes.consulter";
    static final String RECEVOIR = "demandes.demandes.recevoir";
    static final String TRAITER = CycleDeVieDesDemandes.PERMISSION;
    static final String ORIENTER = "demandes.orientations.gerer";
    static final String CONSULTER_LES_LISTES = "demandes.listes-d-attente.consulter";
    static final String GERER_LES_LISTES = "demandes.listes-d-attente.gerer";

    private final SourcesDesDemandes sources;
    private final PorteeDesEquipes portee;

    AccesAuxDemandes(SourcesDesDemandes sources) {
        this.sources = sources;
        this.portee = new PorteeDesEquipes(sources.organisation());
    }

    SourcesDesDemandes sources() {
        return sources;
    }

    static void exigerLaConsultation(ContexteAutorisation contexte) {
        contexte.exigerPermission("demandes.demandes.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION);
    }

    static void exigerLaReception(ContexteAutorisation contexte) {
        contexte.exigerPermission("demandes.demandes.recevoir", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION);
    }

    static void exigerLeTraitement(ContexteAutorisation contexte) {
        contexte.exigerPermission("demandes.demandes.traiter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
    }

    static void exigerLOrientation(ContexteAutorisation contexte) {
        contexte.exigerPermission("demandes.orientations.gerer", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
    }

    static void exigerLaConsultationDesListes(ContexteAutorisation contexte) {
        contexte.exigerPermission("demandes.listes-d-attente.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION);
    }

    static void exigerLaGestionDesListes(ContexteAutorisation contexte) {
        contexte.exigerPermission("demandes.listes-d-attente.gerer", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
    }

    /** La demande, si elle existe dans l'établissement et que la portée de cette permission la couvre. */
    DemandeDeService demande(ContexteAutorisation contexte, String identifiant, String permission) {
        DemandeDeService demande = sources.demandes().demande(contexte, cle(identifiant))
                .orElseThrow(() -> introuvable(identifiant));
        contexte.exigerMemeEtablissement(demande.etablissement());
        if (!couvre(contexte, permission, demande.equipe())) {
            throw introuvable(identifiant);
        }
        return demande;
    }

    boolean couvre(ContexteAutorisation contexte, String permission, IdentifiantEquipe equipe) {
        return portee.de(contexte, permission).couvre(Optional.of(equipe));
    }

    void exigerLaPortee(ContexteAutorisation contexte, String permission, IdentifiantEquipe equipe) {
        if (!couvre(contexte, permission, equipe)) {
            throw new AccesRefuse("refus.application.demande.equipe-votres-votre-role-limite-geste-vos",
                    "Cette équipe n'est pas l'une des vôtres : votre rôle limite ce geste à vos équipes.");
        }
    }

    PorteeDeLecture porteeDe(ContexteAutorisation contexte, String permission) {
        return portee.de(contexte, permission);
    }

    /** Une équipe active de l'établissement : on ne confie pas une demande à une équipe dissoute. */
    Equipe equipeActive(ContexteAutorisation contexte, UUID equipe) {
        if (equipe == null) {
            throw new RegleMetierViolee("refus.application.demande.demande-releve-toujours-equipe-choisissez",
                    "Une demande relève toujours d'une équipe : choisissez-la.");
        }
        Equipe trouvee = sources.organisation().equipe(contexte, new IdentifiantEquipe(equipe))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.demande.equipe-introuvable",
                        "Équipe introuvable : {{equipe}}",
                        ParametreDeRefus.texte("equipe", String.valueOf(equipe))));
        if (!trouvee.estActive()) {
            throw new RegleMetierViolee("refus.application.demande.equipe-desactivee",
                    "L'équipe « {{trouvee}} » est désactivée.",
                    ParametreDeRefus.texte("trouvee", String.valueOf(trouvee.libelle())));
        }
        return trouvee;
    }

    DefinitionDeCycleDeVie cycleDe(DemandeDeService demande) {
        return sources.cycles().version(demande.etablissement(), CycleDeVieDesDemandes.OBJET,
                demande.position().version());
    }

    DemandeDeService.Acte acte(ContexteAutorisation contexte) {
        return new DemandeDeService.Acte(sources.identifiants().get(), contexte.identifiantUtilisateur(),
                maintenant(contexte));
    }

    Instant maintenant(ContexteAutorisation contexte) {
        return sources.calendrier().horlogeDe(contexte.etablissement()).instant();
    }

    static UUID cle(String identifiant) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException | NullPointerException malForme) {
            throw introuvable(identifiant);
        }
    }

    private static RessourceIntrouvable introuvable(String identifiant) {
        return new RessourceIntrouvable("refus.application.demande.demande-introuvable",
                "Demande introuvable : {{identifiant}}",
                ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
    }
}
