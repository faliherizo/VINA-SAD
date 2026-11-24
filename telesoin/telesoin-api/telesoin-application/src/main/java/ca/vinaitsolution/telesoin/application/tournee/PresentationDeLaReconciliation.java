package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.application.tournee.ServicesDeLaReconciliation.EtatDuService;
import ca.vinaitsolution.telesoin.application.tournee.ServicesDeLaReconciliation.ServiceConstate;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaReconciliation.VueChamp;
import ca.vinaitsolution.telesoin.domain.tournee.ConflitDeTerrain;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Les deux côtés d'un conflit, en champs nommés (ADR-0084) : ce que l'intervenant a saisi hors ligne, et ce que le
 * serveur sait de la visite. Les identifiants de référentiel sont dits par leurs libellés; les heures sont celles
 * de l'établissement.
 */
final class PresentationDeLaReconciliation {

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private PresentationDeLaReconciliation() {
    }

    /** La saisie, champ par champ si elle se relit; sinon son contenu en clair, tel qu'il a été gardé. */
    static List<VueChamp> saisie(ConflitDeTerrain conflit, Optional<CommandeDeSaisie> relue, EtatDuService etat,
                                 ZoneId fuseau) {
        List<VueChamp> champs = new ArrayList<>();
        if (relue.isEmpty()) {
            ajouter(champs, "Saisie", conflit.recue().issue().contenu().orElse(null));
            return champs;
        }
        Map<UUID, String> libelles = etat.libelles();
        SaisieDeConfirmation confirmation = relue.get().confirmation();
        if (confirmation != null) {
            ajouter(champs, "Statut", libelle(libelles, confirmation.statut()));
            ajouter(champs, "Début", heure(confirmation.debut()));
            ajouter(champs, "Fin", heure(confirmation.fin()));
            ajouter(champs, "Durée (min)", confirmation.dureeMinutes());
            ajouter(champs, "Motif de non-réalisation", libelle(libelles, confirmation.motif()));
            ajouter(champs, "Précision", confirmation.precision());
            return champs;
        }
        SaisieDeNote note = relue.get().note();
        ajouter(champs, "Type de note", libelle(libelles, note.type()));
        ajouter(champs, "Réalisée le", heure(LocalDateTime.ofInstant(note.realiseeA(), fuseau)));
        ajouter(champs, "Durée (min)", note.dureeMinutes());
        ajouter(champs, "Résumé", note.resume());
        return champs;
    }

    /** La visite planifiée et, s'il a été confirmé, le service rendu en vigueur. */
    static List<VueChamp> serveur(EtatDuService etat) {
        List<VueChamp> champs = new ArrayList<>();
        ajouter(champs, "Jour", etat.jour());
        ajouter(champs, "Prévu", heure(etat.debutPrevu()) + " – " + heure(etat.finPrevue()));
        ajouter(champs, "Service", etat.service());
        if (etat.constate().isEmpty()) {
            ajouter(champs, "Service rendu", "Pas encore confirmé");
            return champs;
        }
        ServiceConstate constate = etat.constate().get();
        ajouter(champs, "Version", constate.numero() + " (" + constate.situation() + ")");
        ajouter(champs, "Statut", constate.statut());
        ajouter(champs, "Début", heure(constate.debut()));
        ajouter(champs, "Fin", heure(constate.fin()));
        ajouter(champs, "Durée (min)", constate.dureeMinutes());
        ajouter(champs, "Motif de non-réalisation", constate.motif());
        ajouter(champs, "Précision", constate.precision());
        ajouter(champs, "Confirmé par", constate.auteur());
        return champs;
    }

    private static String libelle(Map<UUID, String> libelles, UUID identifiant) {
        return identifiant == null ? null : libelles.getOrDefault(identifiant, identifiant.toString());
    }

    private static String heure(LocalDateTime moment) {
        return moment == null ? null : moment.format(HEURE);
    }

    private static void ajouter(List<VueChamp> champs, String libelle, Object valeur) {
        if (valeur != null && !valeur.toString().isBlank()) {
            champs.add(new VueChamp(libelle, valeur.toString()));
        }
    }
}
