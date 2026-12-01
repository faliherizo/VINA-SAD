package ca.vinaitsolution.telesoin.application.espaceusager;

import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.application.mesure.EnregistrerMesureRecue;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

/**
 * Saisie manuelle d'une mesure depuis l'espace de l'usager, d'un proche ou du personnel d'un milieu
 * de vie.
 *
 * <p>C'est l'une des voies de rechange promises au document 2 de la réponse à l'avis : un usager
 * sans appareil connecté, ou dont la passerelle est hors service, reste suivi. Le
 * {@link ModeCollecte} déduit du rôle est <strong>déterminé côté serveur</strong> et jamais reçu du
 * client : une saisie ne doit pas pouvoir se faire passer pour une mesure instrumentale, sans quoi
 * l'analyse de l'évaluation confondrait valeur mesurée et valeur déclarée.
 *
 * <p>Un professionnel saisit pour l'usager par {@code telesurveillance.mesures.saisir-pour-autrui}
 * (FONC-T01) : tenue d'un rôle d'équipe, sur les seuls usagers de ses équipes. L'usager, son proche
 * et le milieu de vie consentis saisissent à leur propre titre, sans cette permission.
 *
 * <p>La saisie d'un professionnel suit en outre la règle de consignation du paramètre (Devis 4.1,
 * ADR-0056) : l'établissement peut réserver la saisie d'un paramètre à certains champs d'exercice. Sans règle
 * définie, la permission seule décide, comme avant. L'usager, ses proches et le milieu de vie n'ont pas de
 * champ d'exercice : la règle ne les vise pas.
 *
 * <p>Le reste du traitement — rapprochement avec l'occurrence attendue, évaluation des seuils,
 * génération d'alertes — est celui de toute mesure : il n'existe pas de chemin parallèle.
 */
public class SaisirMesureParUsager {

    private final EnregistrerMesureRecue enregistrerMesureRecue;
    private final PorteeDAccesAuDossier acces;
    private final ReglesDeConsignation regles;
    private final Clock horloge;

    /** Sans registre des règles : la permission seule décide, comme avant ADR-0056. */
    public SaisirMesureParUsager(EnregistrerMesureRecue enregistrerMesureRecue,
                                 PorteeDAccesAuDossier acces, Clock horloge) {
        this(enregistrerMesureRecue, acces, ReglesDeConsignation.AUCUNE, horloge);
    }

    public SaisirMesureParUsager(EnregistrerMesureRecue enregistrerMesureRecue, PorteeDAccesAuDossier acces,
                                 ReglesDeConsignation regles, Clock horloge) {
        this.enregistrerMesureRecue = enregistrerMesureRecue;
        this.acces = acces;
        this.regles = regles;
        this.horloge = horloge;
    }

    public record Commande(IdentifiantUsager usager, Parametre parametre, BigDecimal valeur,
                           Instant priseA) {
    }

    @Journalise(ActeJournalise.SAISIR_MESURE)
    public EnregistrerMesureRecue.Resultat executer(ContexteAutorisation contexte, Commande commande) {
        Instant maintenant = horloge.instant();

        acces.exigerLAcces(contexte, commande.usager(), AccesAuDossier.Action.SAISIR_UNE_MESURE);
        ModeCollecte mode = modeSelonLeRole(contexte);
        if (mode == ModeCollecte.SAISIE_INTERVENANT) {
            regles.exigerOuverte(contexte, NatureDeConsignation.PARAMETRE_DE_MESURE, commande.parametre().name());
        }

        Instant priseA = commande.priseA() != null ? commande.priseA() : maintenant;
        // Même tolérance que pour un appareil : l'horloge d'un téléphone dérive elle aussi, et
        // refuser une saisie parce qu'elle avance de deux secondes serait incompréhensible.
        if (!Mesure.heureDePrisePlausible(priseA, maintenant)) {
            throw new RegleMetierViolee("refus.application.espaceusager.heure-prise-indiquee-futur-verifiez-date-appareil",
                    "L'heure de prise indiquée est dans le futur : vérifiez la date de l'appareil.");
        }

        return enregistrerMesureRecue.executer(new EnregistrerMesureRecue.Commande(
                commande.usager(), commande.parametre(), commande.valeur(), priseA, null, mode));
    }

    /** Le mode de collecte découle du rôle du saisisseur, jamais d'un paramètre de la requête. */
    private ModeCollecte modeSelonLeRole(ContexteAutorisation contexte) {
        if (contexte.possede(Role.ROLE_TS_USAGER)) {
            return ModeCollecte.SAISIE_USAGER;
        }
        if (contexte.possede(Role.ROLE_TS_PROCHE)) {
            return ModeCollecte.SAISIE_PROCHE;
        }
        if (contexte.possede(Role.ROLE_TS_MILIEU_VIE)) {
            return ModeCollecte.SAISIE_MILIEU_VIE;
        }
        return ModeCollecte.SAISIE_INTERVENANT;
    }
}
