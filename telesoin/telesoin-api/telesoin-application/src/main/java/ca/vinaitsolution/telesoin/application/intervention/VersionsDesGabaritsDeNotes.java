package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.intervention.DepotGabaritsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotRetraitsDeGabarits;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.VersionDeGabarit;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Versions publiées des gabarits de notes et leur retrait daté et motivé (critère 4.10 du Devis, US-615,
 * ADR-0219) — le cycle des formulaires ({@code RetirerUneVersion}), appliqué aux gabarits.
 *
 * <p>Lire les versions demande la permission de configurer les outils cliniques; retirer demande celle qui
 * retire une version de formulaire ({@code questionnaires.versions.retirer}) : soustraire un outil aux
 * intervenantes se décide avec plus de précaution que le reformuler. Un retrait ne se reprend ni ne se
 * répète; republier rend le gabarit de nouveau disponible, sous une version nouvelle.
 */
public class VersionsDesGabaritsDeNotes {

    private static final String CONFIGURER = "questionnaires.questionnaires.configurer";
    private static final String RETIRER = "questionnaires.versions.retirer";

    private final DepotGabaritsDeNotes gabarits;
    private final DepotRetraitsDeGabarits retraits;
    private final Clock horloge;

    public VersionsDesGabaritsDeNotes(DepotGabaritsDeNotes gabarits, DepotRetraitsDeGabarits retraits, Clock horloge) {
        this.gabarits = gabarits;
        this.retraits = retraits;
        this.horloge = horloge;
    }

    /** Ce qu'il faut pour retirer une version : à partir de quand (maintenant si absent), et pourquoi. */
    public record Commande(String code, int version, Instant effectifA, String motif) {
    }

    /** La version en vigueur de chaque gabarit de l'établissement, avec son retrait s'il en a un. */
    public List<VersionDeGabarit> lister(ContexteAutorisation contexte) {
        contexte.exigerPermission(CONFIGURER, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        List<RetraitDeVersion> consignes = retraits.retraits(contexte.etablissement());
        return gabarits.enVigueur(contexte.etablissement()).stream()
                .map(gabarit -> VersionDeGabarit.parmi(gabarit, consignes))
                .toList();
    }

    /** Toutes les versions publiées d'un gabarit, la plus récente d'abord, chacune avec son retrait. */
    public List<VersionDeGabarit> versions(ContexteAutorisation contexte, String code) {
        contexte.exigerPermission(CONFIGURER, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        List<RetraitDeVersion> consignes = retraits.retraits(contexte.etablissement(), code);
        return gabarits.versions(contexte.etablissement(), code).stream()
                .map(gabarit -> VersionDeGabarit.parmi(gabarit, consignes))
                .toList();
    }

    /** Retire une version publiée, à partir de maintenant ou d'une date à venir, pour un motif dit. */
    @Journalise(ActeJournalise.RETIRER_UNE_VERSION_DE_GABARIT_DE_NOTE)
    public RetraitDeVersion retirer(ContexteAutorisation contexte, Commande commande) {
        contexte.exigerPermission(RETIRER, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        GabaritDeNote version = gabarits.versions(contexte.etablissement(), commande.code()).stream()
                .filter(publiee -> publiee.version() == commande.version())
                .findFirst()
                .orElseThrow(() -> new RessourceIntrouvable(
                        "refus.application.intervention.version-gabarit-note-introuvable",
                        "Version {{version}} du gabarit de note « {{code}} » introuvable.",
                        ParametreDeRefus.texte("version", String.valueOf(commande.version())),
                        ParametreDeRefus.texte("code", String.valueOf(commande.code()))));
        if (version.retraitParmi(retraits.retraits(contexte.etablissement(), version.code())).isPresent()) {
            throw new RegleMetierViolee("refus.application.intervention.version-gabarit-note-deja-retiree",
                    "La version {{version}} du gabarit « {{libelle}} » est déjà retirée : un retrait ne se reprend "
                    + "ni ne se répète. Publiez une nouvelle version.",
                    ParametreDeRefus.texte("version", String.valueOf(version.version())),
                    ParametreDeRefus.texte("libelle", version.libelle()));
        }
        RetraitDeVersion retrait = version.retirer(commande.effectifA(), contexte.identifiantUtilisateur(),
                commande.motif(), horloge.instant());
        retraits.consigner(retrait);
        return retrait;
    }
}
