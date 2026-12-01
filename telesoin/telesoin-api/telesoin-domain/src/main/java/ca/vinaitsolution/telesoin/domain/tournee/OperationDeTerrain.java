package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Une saisie faite sur l'appareil de l'intervenant, telle qu'il la soumet au retour du réseau (critère 6.9
 * du Devis, ADR-0050).
 *
 * <p>L'<strong>identifiant client</strong> est tiré par l'appareil au moment de la saisie et voyage avec
 * elle à chaque nouvel essai : c'est lui qui rend la synchronisation idempotente — un lot renvoyé parce que
 * la réponse s'est perdue ne rejoue rien. La <strong>version attendue</strong> est celle que le paquet de
 * tournée annonçait pour l'occurrence au téléchargement.
 *
 * @param saisieA instant de la saisie sur l'appareil; une saisie datée de plus de cinq minutes dans l'avenir
 *                trahit une horloge déréglée, et la note d'intervention qui en découlerait serait datée à tort
 */
public record OperationDeTerrain(UUID identifiantClient, NatureDOperation nature, UUID occurrence,
                                 int versionAttendue, Instant saisieA) {

    /** Dérive tolérée entre l'horloge de l'appareil et celle du serveur. */
    public static final Duration DERIVE_TOLEREE = Duration.ofMinutes(5);

    public OperationDeTerrain {
        if (identifiantClient == null || nature == null || occurrence == null || saisieA == null) {
            throw new RegleMetierViolee("refus.domaine.tournee.saisie-terrain-porte-identifiant-nature-occurrence-instant",
                    "Une saisie de terrain porte son identifiant, sa nature, son occurrence et "
                    + "l'instant de la saisie.");
        }
        if (versionAttendue < 0) {
            throw new RegleMetierViolee("refus.domaine.tournee.version-attendue-saisie-terrain-jamais-negative",
                    "La version attendue d'une saisie de terrain n'est jamais négative.");
        }
    }

    /** Refuse une saisie datée dans l'avenir au-delà de la dérive tolérée. */
    public void exigerPasseeA(Instant maintenant) {
        if (saisieA.isAfter(maintenant.plus(DERIVE_TOLEREE))) {
            throw new RegleMetierViolee("refus.domaine.tournee.saisie-datee-avenir-verifiez-heure-appareil",
                    "La saisie est datée dans l'avenir : vérifiez l'heure de l'appareil.");
        }
    }

    /**
     * Vrai si la saisie a été faite sur un état qui n'est plus celui du serveur : quelqu'un a confirmé ou
     * corrigé le service depuis le téléchargement. Une nature non versionnée n'est jamais en conflit.
     */
    public boolean estEnConflitAvec(int versionActuelle) {
        return nature.estVersionnee() && versionActuelle != versionAttendue;
    }

    /** Vrai si cette saisie est celle qu'une opération déjà reçue sous le même identifiant désignait. */
    public boolean designeLaMemeSaisieQue(OperationDeTerrain recue) {
        return nature == recue.nature && occurrence.equals(recue.occurrence);
    }
}
