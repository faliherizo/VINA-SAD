package ca.vinaitsolution.telesoin.application.protocole;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.BrouillonProtocole;
import ca.vinaitsolution.telesoin.domain.protocole.DepotRedactionProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.ParametreSuivi;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import java.time.Clock;
import java.util.List;

/**
 * Rédaction d'un protocole par un pilote clinique, sans programmation (section 10.3 de l'avis).
 *
 * <p>C'est l'écart le plus structurant relevé à la validation : jusqu'ici, tout protocole passait par
 * une insertion en base. L'avis exige explicitement que la configuration soit possible « sans
 * programmation » — c'est ce qui rend l'Établissement autonome vis-à-vis du fournisseur.
 *
 * <p>Chaque enregistrement valide le brouillon dans son ensemble : une tolérance qui ferait se
 * chevaucher deux échéances, une règle portant sur un paramètre non suivi ou deux règles de même code
 * sont refusées à la saisie, avec un message désignant le problème.
 */
public class RedigerProtocole {

    private final DepotRedactionProtocoles depot;
    private final Clock horloge;

    public RedigerProtocole(DepotRedactionProtocoles depot, Clock horloge) {
        this.depot = depot;
        this.horloge = horloge;
    }

    public record CommandeCreation(String code, String libelle) {
    }

    public record CommandeRedaction(String code, String libelle, List<ParametreSuivi> parametres,
                                    List<RegleAlerte> regles, List<String> questionnaires) {
    }

    @Journalise(ActeJournalise.CONFIGURER_PROTOCOLE)
    public String creer(ContexteAutorisation contexte, CommandeCreation commande) {
        contexte.exigerPermission("telesurveillance.protocoles.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        depot.brouillon(contexte, commande.code()).ifPresent(existant -> {
            throw new ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee(
                    "Un brouillon porte déjà le code « %s ».".formatted(commande.code()));
        });

        BrouillonProtocole brouillon = BrouillonProtocole.creer(commande.code(),
                contexte.etablissement(), commande.libelle(), contexte.identifiantUtilisateur(),
                horloge.instant());

        depot.enregistrerBrouillon(brouillon);
        return brouillon.code();
    }

    @Journalise(ActeJournalise.CONFIGURER_PROTOCOLE)
    public void enregistrer(ContexteAutorisation contexte, CommandeRedaction commande) {
        contexte.exigerPermission("telesurveillance.protocoles.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        BrouillonProtocole brouillon = charger(contexte, commande.code());
        brouillon.renommer(commande.libelle());

        // Paramètres et questionnaires d'abord : les règles sont validées contre les deux. Une
        // règle qui observe une réponse exige que le questionnaire soit rattaché, et rattacher
        // après aurait refusé une rédaction pourtant complète — le formulaire envoie tout d'un
        // seul tenant.
        brouillon.definirLesParametres(commande.parametres(), contexte.identifiantUtilisateur(),
                horloge.instant());

        if (commande.questionnaires() != null) {
            commande.questionnaires().forEach(code -> brouillon.rattacherUnQuestionnaire(code,
                    contexte.identifiantUtilisateur(), horloge.instant()));
        }

        brouillon.definirLesRegles(commande.regles(), contexte.identifiantUtilisateur(),
                horloge.instant());

        depot.enregistrerBrouillon(brouillon);
    }

    public BrouillonProtocole consulter(ContexteAutorisation contexte, String code) {
        contexte.exigerPermission("telesurveillance.protocoles.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_ADMINISTRATION);
        return charger(contexte, code);
    }

    public Page<BrouillonProtocole> lister(ContexteAutorisation contexte, Pagination pagination) {
        contexte.exigerPermission("telesurveillance.protocoles.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_ADMINISTRATION);
        return depot.brouillons(contexte, pagination);
    }

    private BrouillonProtocole charger(ContexteAutorisation contexte, String code) {
        BrouillonProtocole brouillon = depot.brouillon(contexte, code)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.protocole.protocole-introuvable",
                        "Protocole introuvable : {{code}}",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
        contexte.exigerMemeEtablissement(brouillon.etablissement());
        return brouillon;
    }
}
