package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.questionnaire.SituationsDeSaisie;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.DepotBrouillonsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotGabaritsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotRetraitsDeGabarits;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Rédaction progressive d'une note d'intervention (critères 4.5 et 4.9 du Devis, ADR-0057) : les gabarits
 * proposés dans la situation, l'ouverture d'un brouillon — vide ou amorcé par un gabarit —, son
 * enregistrement au fil de la frappe, sa reprise, puis son inscription en note ou sa suppression.
 *
 * <p>Mêmes droits que la consignation : la permission de consigner et la portée d'équipe sur l'usager. Un
 * brouillon n'est lu que par son auteur; pour toute autre personne, il n'existe pas — un brouillon n'est pas
 * une note, et le montrer serait le faire lire comme tel.
 *
 * <p>L'inscription obéit aux règles de la consignation ({@link DocumenterUneIntervention#preparer}) : suivi
 * ouvert, type actif, champ d'exercice (ADR-0039). La note et la clôture du brouillon s'écrivent ensemble; un
 * refus laisse le brouillon en cours, rien de ce qui a été rédigé ne se perd.
 */
public class RedigerUneNote {

    private static final String CONSIGNER = "dossier-sante.dossier.consigner";
    private static final int BROUILLONS_LUS = 50;

    /**
     * Les ports lus et écrits, regroupés pour garder une signature courte; les retraits datés des gabarits
     * (US-615) disent lesquels ne se proposent plus.
     */
    public record Ports(DepotBrouillonsDeNotes brouillons, DepotGabaritsDeNotes gabarits,
                        DepotRetraitsDeGabarits retraitsDeGabarits, SituationsDeSaisie situations,
                        PorteeDuDossier portee) {
    }

    /** Ce que l'ouverture demande : le gabarit choisi, s'il y en a un, et le contexte déclaré. */
    public record Ouverture(String gabarit, String contexteDIntervention) {
    }

    private final Ports ports;
    private final DocumenterUneIntervention documenter;
    private final Supplier<UUID> identifiants;
    private final Clock horloge;

    public RedigerUneNote(Ports ports, DocumenterUneIntervention documenter, Supplier<UUID> identifiants,
                          Clock horloge) {
        this.ports = ports;
        this.documenter = documenter;
        this.identifiants = identifiants;
        this.horloge = horloge;
    }

    /**
     * Les gabarits actifs qui s'appliquent à la situation (critère 4.9) et dont le type, s'il en impose un,
     * est ouvert à la personne (critère 4.1) : un gabarit qu'on ne pourrait pas inscrire n'est pas offert.
     */
    @Journalise(ActeJournalise.CONSULTER_LES_BROUILLONS_DE_NOTE)
    public List<GabaritDeNote> gabaritsProposes(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                String contexteDIntervention) {
        exigerRedacteur(contexte, usager);
        SituationDeSaisie situation = ports.situations().situation(contexte, usager, contexteDIntervention);
        List<RetraitDeVersion> retraits = ports.retraitsDeGabarits().retraits(contexte.etablissement());
        Instant maintenant = horloge.instant();
        return ports.gabarits().enVigueur(contexte.etablissement()).stream()
                .filter(gabarit -> gabarit.estProposeA(situation, retraits, maintenant))
                .filter(gabarit -> gabarit.type() == null || documenter.typeOuvert(contexte, gabarit.type()))
                .toList();
    }

    /** Ouvre un brouillon, amorcé par le gabarit s'il est nommé — et seulement s'il s'applique. */
    @Journalise(ActeJournalise.REDIGER_UN_BROUILLON_DE_NOTE)
    public BrouillonDeNote ouvrir(ContexteAutorisation contexte, IdentifiantUsager usager, Ouverture ouverture) {
        UsagerInscrit inscrit = exigerLaRedaction(contexte, usager);
        String code = ouverture.gabarit() == null || ouverture.gabarit().isBlank() ? null : ouverture.gabarit().trim();
        Optional<GabaritDeNote> gabarit = code == null ? Optional.empty()
                : Optional.of(gabaritApplicable(contexte, usager, code, ouverture.contexteDIntervention()));
        BrouillonDeNote brouillon = BrouillonDeNote.ouvrir(new BrouillonDeNote.Ouverture(identifiants.get(),
                inscrit.etablissement(), inscrit.usager(), contexte.identifiantUtilisateur(),
                gabarit.map(GabaritDeNote::utilise).orElse(null), horloge.instant()),
                gabarit.map(GabaritDeNote::amorce).orElse(BrouillonDeNote.Contenu.VIDE));
        ports.brouillons().enregistrer(brouillon);
        return brouillon;
    }

    /** Les brouillons en cours de la personne pour cet usager — ce qu'elle peut reprendre. */
    @Journalise(ActeJournalise.CONSULTER_LES_BROUILLONS_DE_NOTE)
    public List<BrouillonDeNote> mesBrouillons(ContexteAutorisation contexte, IdentifiantUsager usager) {
        exigerRedacteur(contexte, usager);
        return ports.brouillons().enCoursDe(contexte, usager, contexte.identifiantUtilisateur(), BROUILLONS_LUS);
    }

    @Journalise(ActeJournalise.CONSULTER_LES_BROUILLONS_DE_NOTE)
    public BrouillonDeNote reprendre(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        exigerRedacteur(contexte, usager);
        return charger(contexte, usager, identifiant);
    }

    /** Enregistre l'état courant du brouillon — sauvegarde automatique comprise. */
    @Journalise(ActeJournalise.REDIGER_UN_BROUILLON_DE_NOTE)
    public BrouillonDeNote enregistrer(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant,
                                       BrouillonDeNote.Contenu contenu) {
        exigerRedacteur(contexte, usager);
        BrouillonDeNote brouillon = charger(contexte, usager, identifiant);
        brouillon.enregistrer(contexte.identifiantUtilisateur(), contenu, horloge.instant());
        ports.brouillons().enregistrer(brouillon);
        return brouillon;
    }

    @Journalise(ActeJournalise.REDIGER_UN_BROUILLON_DE_NOTE)
    public void supprimer(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        exigerRedacteur(contexte, usager);
        BrouillonDeNote brouillon = charger(contexte, usager, identifiant);
        brouillon.supprimer(contexte.identifiantUtilisateur(), horloge.instant());
        ports.brouillons().enregistrer(brouillon);
    }

    /**
     * Inscrit le brouillon en note, par un geste explicite : la note entre au dossier, en ajout seul, et le
     * brouillon se ferme. Rend l'identifiant de la note.
     */
    @Journalise(ActeJournalise.CONSIGNER_INTERVENTION)
    public String inscrire(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        exigerRedacteur(contexte, usager);
        BrouillonDeNote brouillon = charger(contexte, usager, identifiant);
        String qui = contexte.identifiantUtilisateur();
        BrouillonDeNote.Contenu contenu = brouillon.aInscrire(qui);
        NoteIntervention note = documenter.preparer(contexte, new DocumenterUneIntervention.CommandeNote(usager,
                contenu.type().valeur(), contenu.texte(), contenu.dureeMinutes(), null, brouillon.realisation(),
                contenu.service() == null ? null : contenu.service().valeur()));
        brouillon.marquerInscrit(qui, note, note.consigneeA());
        ports.brouillons().inscrire(brouillon, note);
        return note.identifiant().toString();
    }

    /** Le gabarit en vigueur, s'il s'applique à la situation et n'est pas retiré à cet instant (US-615). */
    private GabaritDeNote gabaritApplicable(ContexteAutorisation contexte, IdentifiantUsager usager, String code,
                                            String contexteDIntervention) {
        GabaritDeNote gabarit = ports.gabarits().enVigueur(contexte.etablissement(), code)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.intervention.gabarit-note-introuvable",
                        "Gabarit de note introuvable : {{code}}",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
        List<String> motifs = gabarit.motifsDeNonProposition(
                ports.situations().situation(contexte, usager, contexteDIntervention),
                ports.retraitsDeGabarits().retraits(contexte.etablissement(), code), horloge.instant());
        if (!motifs.isEmpty()) {
            throw new RegleMetierViolee("refus.application.intervention.applique-situation",
                    "« {{gabarit}} » ne s'applique pas à cette situation — {{motifs}}.",
                    ParametreDeRefus.texte("gabarit", String.valueOf(gabarit.libelle())),
                    ParametreDeRefus.texte("motifs", String.valueOf(String.join("; ", motifs))));
        }
        return gabarit;
    }

    private void exigerRedacteur(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission(CONSIGNER, Role.ROLE_TS_INTERVENANT);
        ports.portee().exiger(contexte, CONSIGNER, usager);
    }

    /** Ouvrir écrit un brouillon rattaché à l'usager : il doit être inscrit dans l'établissement (C-2026-006). */
    private UsagerInscrit exigerLaRedaction(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission(CONSIGNER, Role.ROLE_TS_INTERVENANT);
        return ports.portee().exigerLEcriture(contexte, CONSIGNER, usager);
    }

    /** Le brouillon de cet usager et de cette personne; pour toute autre, il n'existe pas. */
    private BrouillonDeNote charger(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        return ports.brouillons().parIdentifiant(contexte, identifiant)
                .filter(brouillon -> brouillon.usager().equals(usager))
                .filter(brouillon -> brouillon.appartientA(contexte.identifiantUtilisateur()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.intervention.brouillon-note-introuvable",
                        "Brouillon de note introuvable."));
    }
}
