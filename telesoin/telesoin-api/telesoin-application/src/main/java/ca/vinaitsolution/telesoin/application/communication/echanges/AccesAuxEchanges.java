package ca.vinaitsolution.telesoin.application.communication.echanges;

import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.MessageDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.NatureDuFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.PartenairesDesEchanges.CompteDePartenaireAdmissible;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce que partagent les cas d'utilisation des échanges (ADR-0182) : qui peut entrer, quels fils il connaît, et la
 * visibilité jugée une fois.
 *
 * <p>Refus par défaut. Une personne de l'établissement entre par {@code communication.echanges.participer}; une
 * personne d'un partenaire n'entre qu'avec son portail et un rattachement actif à un partenaire actif, et ne connaît que
 * les groupes transverses où l'établissement l'a invitée. Un fil où l'on ne participe pas — ou plus, sans y avoir
 * jamais participé — est <strong>introuvable</strong> (404), jamais interdit : son existence même ne se révèle pas.
 */
final class AccesAuxEchanges {

    private final SourcesDesEchanges sources;

    AccesAuxEchanges(SourcesDesEchanges sources) {
        this.sources = sources;
    }

    /** La personne qui lit, et le partenaire au nom duquel elle agit s'il y a lieu. */
    record Lecteur(String compte, Optional<CompteDePartenaireAdmissible> partenaire) {

        boolean estPartenaire() {
            return partenaire.isPresent();
        }
    }

    /** Une personne de l'établissement qui échange, ou une personne d'un partenaire actif; personne d'autre. */
    Lecteur exigerLAcces(ContexteAutorisation contexte) {
        if (contexte.possedePermission("communication.echanges.participer", Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION)) {
            return new Lecteur(contexte.identifiantUtilisateur(), Optional.empty());
        }
        if (contexte.possedePermission("partenaires.portail.utiliser", Role.ROLE_TS_PARTENAIRE)) {
            return sources.annuaire().partenaires().duCompte(contexte, contexte.identifiantUtilisateur())
                    .map(partenaire -> new Lecteur(contexte.identifiantUtilisateur(), Optional.of(partenaire)))
                    .orElseThrow(() -> new AccesRefuse("refus.application.communication.echanges.partenaire-inactif",
                            "Votre compte n'est rattaché à aucun partenaire actif : adressez-vous à l'établissement."));
        }
        throw new AccesRefuse("refus.application.communication.echanges.permission-requise",
                "Les échanges entre intervenants vous sont fermés : la permission « {{permission}} » est requise.",
                ParametreDeRefus.texte("permission", "communication.echanges.participer"));
    }

    /** Une personne de l'établissement : un partenaire n'ouvre ni fil à deux ni annuaire. */
    Lecteur exigerUnePersonneDeLEtablissement(ContexteAutorisation contexte) {
        Lecteur lecteur = exigerLAcces(contexte);
        if (lecteur.estPartenaire()) {
            throw new AccesRefuse("refus.application.communication.echanges.reserve-a-l-etablissement",
                    "Un partenaire échange dans les groupes où l'établissement l'invite, et là seulement.");
        }
        return lecteur;
    }

    static void exigerDAnimer(ContexteAutorisation contexte) {
        contexte.exigerPermission("communication.echanges.animer", Role.ROLE_TS_PILOTAGE);
    }

    static boolean peutAnimer(ContexteAutorisation contexte) {
        return contexte.possedePermission("communication.echanges.animer", Role.ROLE_TS_PILOTAGE);
    }

    /** Le fil que le lecteur connaît, composé; introuvable sinon. */
    Fil filLisible(ContexteAutorisation contexte, Lecteur lecteur, String identifiant) {
        return sources.depots().echanges().fil(contexte, cle(identifiant, "fil"))
                .map(fil -> compose(contexte, fil))
                .filter(fil -> fil.connait(lecteur.compte()))
                .filter(fil -> !lecteur.estPartenaire() || fil.nature() == NatureDuFil.TRANSVERSE)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.communication.echanges.fil-introuvable",
                        "Fil d'échanges introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }

    /** Le message de ce fil que le lecteur peut lire; introuvable sinon. */
    MessageDEchange messageLisible(ContexteAutorisation contexte, Fil fil, String lecteur, String identifiant) {
        return sources.depots().echanges().message(contexte, cle(identifiant, "message"))
                .filter(message -> message.fil().equals(fil.identifiant()))
                .filter(message -> fil.dansLaPortee(lecteur, message))
                .orElseThrow(() -> new RessourceIntrouvable(
                        "refus.application.communication.echanges.message-introuvable",
                        "Message introuvable dans ce fil : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }

    /**
     * Les fils que le lecteur connaît : les groupes de ses équipes actives — ouverts à leur première lecture —, puis
     * les groupes transverses et les fils à deux où il a participé un jour. Un partenaire n'a que ses groupes.
     */
    List<Fil> filsConnus(ContexteAutorisation contexte, Lecteur lecteur, Instant maintenant) {
        List<Fil> fils = new ArrayList<>();
        if (!lecteur.estPartenaire()) {
            sources.annuaire().organisation().equipesDe(contexte, lecteur.compte()).stream()
                    .filter(Equipe::estActive).filter(equipe -> equipe.compte(lecteur.compte()))
                    .map(equipe -> filDEquipe(contexte, equipe, maintenant)).forEach(fils::add);
        }
        sources.depots().echanges().filsDe(contexte, lecteur.compte()).stream()
                .filter(fil -> !lecteur.estPartenaire() || fil.nature() == NatureDuFil.TRANSVERSE)
                .filter(fil -> fil.connait(lecteur.compte()))
                .forEach(fils::add);
        return fils;
    }

    private Fil filDEquipe(ContexteAutorisation contexte, Equipe equipe, Instant maintenant) {
        return sources.depots().echanges().filDEquipe(contexte, equipe.identifiant())
                .orElseGet(() -> {
                    sources.depots().echanges().creer(Fil.dEquipe(new Fil.Creation(contexte.etablissement(),
                            "systeme", maintenant, sources.temps().identifiants()), equipe.identifiant(),
                            equipe.libelle()));
                    return sources.depots().echanges().filDEquipe(contexte, equipe.identifiant()).orElseThrow();
                }).composeDe(equipe.membres());
    }

    /** Le groupe d'une équipe reçoit ses membres actuels; une équipe désactivée n'en a plus. */
    Fil compose(ContexteAutorisation contexte, Fil fil) {
        Optional<IdentifiantEquipe> equipe = fil.equipe();
        if (equipe.isEmpty()) {
            return fil;
        }
        return fil.composeDe(sources.annuaire().organisation().equipe(contexte, equipe.get())
                .filter(Equipe::estActive).map(Equipe::membres).orElseGet(java.util.Set::of));
    }

    /**
     * Les noms à montrer : le nom d'affichage des comptes de l'établissement, suivi du partenaire pour une personne
     * d'un partenaire. Un compte inconnu se montre par son identifiant.
     */
    Noms noms(ContexteAutorisation contexte) {
        Map<String, String> noms = new HashMap<>();
        sources.annuaire().comptes().deLEtablissement(contexte, contexte.etablissement())
                .forEach(compte -> noms.put(compte.identifiant(), compte.nomAffichage()));
        Map<String, String> partenaires = new HashMap<>();
        sources.annuaire().partenaires().admissibles(contexte)
                .forEach(admissible -> partenaires.put(admissible.compte(), admissible.nomDuPartenaire()));
        return new Noms(noms, partenaires);
    }

    /** Les noms d'affichage, et le partenaire de chaque compte de partenaire. */
    record Noms(Map<String, String> comptes, Map<String, String> partenaires) {

        String de(String compte) {
            return compte == null ? null : comptes.getOrDefault(compte, compte);
        }

        String partenaireDe(String compte) {
            return partenaires.get(compte);
        }
    }

    /**
     * Les comptes actifs de l'établissement qui peuvent échanger et ne sont pas des comptes de partenaire, triés, sans
     * le lecteur.
     */
    List<CompteUtilisateur> collegues(ContexteAutorisation contexte, String lecteur, Noms noms) {
        return sources.annuaire().comptes().deLEtablissement(contexte, contexte.etablissement()).stream()
                .filter(CompteUtilisateur::estActif)
                .filter(compte -> !compte.identifiant().equals(lecteur))
                .filter(compte -> sources.annuaire().participants().peutEchanger(contexte, compte))
                .filter(compte -> noms.partenaireDe(compte.identifiant()) == null)
                .sorted(java.util.Comparator.comparing(CompteUtilisateur::nomAffichage))
                .toList();
    }

    /** Un collègue actif de l'établissement qui peut échanger, hors partenaires; refus sinon. */
    String exigerUnCollegue(ContexteAutorisation contexte, String compte) {
        String nomme = compte == null ? "" : compte.strip();
        Noms noms = noms(contexte);
        boolean connu = collegues(contexte, "", noms).stream().anyMatch(c -> c.identifiant().equals(nomme));
        if (!connu) {
            throw new RessourceIntrouvable("refus.application.communication.echanges.collegue-introuvable",
                    "Aucun compte actif de l'établissement ne porte cet identifiant : {{compte}}",
                    ParametreDeRefus.texte("compte", nomme));
        }
        return nomme;
    }

    static UUID cle(String identifiant, String quoi) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException | NullPointerException malForme) {
            throw new RessourceIntrouvable("refus.application.communication.echanges.identifiant-introuvable",
                    "Introuvable ({{quoi}}) : {{identifiant}}", ParametreDeRefus.texte("quoi", quoi),
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
    }
}
