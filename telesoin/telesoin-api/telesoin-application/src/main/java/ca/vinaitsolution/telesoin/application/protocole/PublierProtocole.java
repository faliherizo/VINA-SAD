package ca.vinaitsolution.telesoin.application.protocole;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.BrouillonProtocole;
import ca.vinaitsolution.telesoin.domain.protocole.DepotRedactionProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.VersionPubliee;
import java.time.Clock;
import java.util.List;

/**
 * Publication d'un brouillon en version immuable (décision d'architecture AD-15).
 *
 * <p>Acte explicite, daté et attribué. Les usagers déjà inscrits restent rattachés à leur version :
 * publier n'a jamais d'effet rétroactif, faute de quoi l'historique des alertes cesserait d'être
 * interprétable — le contraire même de ce que garantit la réponse à la question 15 de l'avis.
 */
public class PublierProtocole {

    private final DepotRedactionProtocoles depot;
    private final Clock horloge;

    public PublierProtocole(DepotRedactionProtocoles depot, Clock horloge) {
        this.depot = depot;
        this.horloge = horloge;
    }

    @Journalise(ActeJournalise.CONFIGURER_PROTOCOLE)
    public int executer(ContexteAutorisation contexte, String code) {
        contexte.exigerPermission("telesurveillance.protocoles.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        BrouillonProtocole brouillon = depot.brouillon(contexte, code)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.protocole.protocole-introuvable",
                        "Protocole introuvable : {{code}}",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
        contexte.exigerMemeEtablissement(brouillon.etablissement());

        int numero = depot.prochainNumeroDeVersion(contexte, code);
        VersionPubliee version = VersionPubliee.depuis(brouillon, numero, horloge.instant(),
                contexte.identifiantUtilisateur());

        depot.publier(version);
        return numero;
    }

    public List<VersionPubliee> versions(ContexteAutorisation contexte, String code) {
        contexte.exigerPermission("telesurveillance.protocoles.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_ADMINISTRATION);
        return depot.versions(contexte, code);
    }
}
