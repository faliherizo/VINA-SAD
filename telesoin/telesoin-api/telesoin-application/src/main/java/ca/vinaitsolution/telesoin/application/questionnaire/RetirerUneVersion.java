package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRedactionQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRetraitsDeVersions;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Retrait daté d'une version publiée (critère 4.10 du Devis, ADR-0032).
 *
 * <p>Réservé à une permission propre, distincte de la rédaction : retirer un outil le soustrait aux
 * intervenantes qui s'en servent, ce qui se décide avec plus de précaution que reformuler une
 * question. Les fiches déjà remplies avec la version retirée restent lisibles avec elle.
 */
public class RetirerUneVersion {


    private final DepotRedactionQuestionnaires depot;
    private final DepotRetraitsDeVersions retraits;
    private final Clock horloge;

    public RetirerUneVersion(DepotRedactionQuestionnaires depot, DepotRetraitsDeVersions retraits, Clock horloge) {
        this.depot = depot;
        this.retraits = retraits;
        this.horloge = horloge;
    }

    /** Ce qu'il faut pour retirer : à partir de quand (maintenant si absent), et pourquoi. */
    public record Commande(String code, int numeroVersion, Instant effectifA, String motif) {
    }

    @Journalise(ActeJournalise.RETIRER_UNE_VERSION)
    public RetraitDeVersion retirer(ContexteAutorisation contexte, Commande commande) {
        contexte.exigerPermission("questionnaires.versions.retirer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        VersionQuestionnaire version = depot.versions(contexte, commande.code()).stream()
                .filter(publiee -> publiee.numeroVersion() == commande.numeroVersion())
                .findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.questionnaire.version-introuvable",
                        "Version {{commande}} de « {{commande2}} » introuvable.",
                        ParametreDeRefus.texte("commande", String.valueOf(commande.numeroVersion())),
                        ParametreDeRefus.texte("commande2", String.valueOf(commande.code()))));
        if (retraits.retraits(contexte, version.code()).stream()
                .anyMatch(retrait -> retrait.numeroVersion() == version.numeroVersion())) {
            throw new RegleMetierViolee("refus.application.questionnaire.version-deja-retiree-retrait-reprend-ni-repete",
                    "La version {{version}} de « {{version2}} » est déjà retirée : un retrait ne se reprend ni ne se répète. Publiez une nouvelle version.",
                    ParametreDeRefus.texte("version", String.valueOf(version.numeroVersion())),
                    ParametreDeRefus.texte("version2", String.valueOf(version.titre())));
        }
        RetraitDeVersion retrait = RetraitDeVersion.decider(version, contexte.etablissement(), commande.effectifA(),
                contexte.identifiantUtilisateur(), commande.motif(), horloge.instant());
        retraits.consigner(retrait);
        return retrait;
    }

    /** Retraits consignés pour un formulaire, que l'écran des versions affiche. */
    @Journalise(ActeJournalise.CONSULTER_LA_CONCEPTION_D_UN_FORMULAIRE)
    public List<RetraitDeVersion> retraits(ContexteAutorisation contexte, String code) {
        contexte.exigerPermission("questionnaires.questionnaires.consulter", Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_ADMINISTRATION);
        return retraits.retraits(contexte, code);
    }
}
