package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.CompteDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.CourrierDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotInvitationsAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.FilDesAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.InvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Invite par courriel les partenaires à ouvrir leur portail quand un avis nouveau les y attend (critère 8.6,
 * ADR-0059) : nouvelle demande, modification, échéance ou action requise. Le traitement est périodique, sous le
 * contexte système de chaque établissement où le module « partenaires » est offert.
 *
 * <p>Seul un partenaire actif, joignable par courriel et doté d'un compte de portail actif est invité : une
 * invitation à ouvrir un portail où personne ne peut entrer n'avertirait de rien. L'invitation ne dit rien de
 * l'avis; le portail, sous les droits du partenaire, dit le reste.
 */
public class InviterLesPartenaires {

    private final AccesAuxPartenaires acces;
    private final Envoi envoi;
    private final SourcesDesAvis sourcesDesAvis;

    /** Vrai si le module « partenaires », donc le portail, est offert à l'établissement du contexte. */
    @FunctionalInterface
    public interface PortailOffert {
        boolean estOffert(ContexteAutorisation contexte);
    }

    /** Où l'on cherche les établissements, si le portail y est offert, et par où l'invitation part et se consigne. */
    public record Envoi(DepotEtablissements etablissements, PortailOffert portail, CourrierDesPartenaires courrier,
                        DepotInvitationsAuPortail invitations) {
    }

    /** @param sourcesDesAvis les modifications de l'établissement dont le portail avise (US-617, ADR-0218) */
    public InviterLesPartenaires(SourcesDesPartenaires sources, Envoi envoi, SourcesDesAvis sourcesDesAvis) {
        this.acces = new AccesAuxPartenaires(sources);
        this.envoi = envoi;
        this.sourcesDesAvis = sourcesDesAvis;
    }

    /** @return le nombre d'invitations remises, pour le journal d'exploitation */
    public int executer() {
        if (!envoi.courrier().estDisponible()) {
            return 0;
        }
        int remises = 0;
        for (Etablissement etablissement : envoi.etablissements().tous()) {
            ContexteAutorisation systeme = ContexteAutorisation.systeme(etablissement.identifiant());
            if (!etablissement.actif() || !envoi.portail().estOffert(systeme)) {
                continue;
            }
            for (Partenaire partenaire : acces.sources().partenaires().partenaires(systeme)) {
                remises += inviter(systeme, partenaire) ? 1 : 0;
            }
        }
        return remises;
    }

    private boolean inviter(ContexteAutorisation systeme, Partenaire partenaire) {
        Optional<String> courriel = Optional.ofNullable(partenaire.fiche().coordonnees().courriel());
        if (!partenaire.estActif() || courriel.isEmpty() || !aUnCompteActif(systeme, partenaire)) {
            return false;
        }
        IdentifiantEtablissement etablissement = systeme.etablissement();
        Instant maintenant = acces.maintenant(systeme);
        Set<InvitationAuPortail.CleDAvis> signales = envoi.invitations().signales(etablissement,
                partenaire.identifiant());
        Optional<Set<InvitationAuPortail.CleDAvis>> nouveaux = InvitationAuPortail.aSignaler(
                fil(systeme, partenaire, maintenant), signales);
        if (nouveaux.isEmpty()) {
            return false;
        }
        InvitationAuPortail invitation = new InvitationAuPortail(acces.sources().identifiants().get(), etablissement,
                partenaire.identifiant(), courriel.get(), nouveaux.get(), maintenant, false);
        boolean remise = envoi.courrier().inviter(invitation);
        // Consignée dans les deux cas : un courriel rejeté se voit, pour que l'établissement corrige la fiche.
        envoi.invitations().consigner(invitation.avecLeResultat(remise));
        return remise;
    }

    private boolean aUnCompteActif(ContexteAutorisation systeme, Partenaire partenaire) {
        return acces.sources().partenaires().comptes(systeme, partenaire.identifiant()).stream()
                .anyMatch(CompteDePartenaire::estActif);
    }

    private List<FilDesAvis.Avis> fil(ContexteAutorisation systeme, Partenaire partenaire, Instant maintenant) {
        return new AvisDuPortail(acces, systeme, maintenant, sourcesDesAvis).composer(partenaire.identifiant(),
                acces.sources().ailleurs().orientations().duPartenaire(systeme, partenaire.identifiant()),
                acces.sources().mandats().duPartenaire(systeme, partenaire.identifiant()),
                acces.sources().partenaires().ententes(systeme, partenaire.identifiant()));
    }
}
