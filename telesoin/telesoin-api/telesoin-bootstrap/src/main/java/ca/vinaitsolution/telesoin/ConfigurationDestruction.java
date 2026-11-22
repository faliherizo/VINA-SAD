package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.cles.GererLesCles;
import ca.vinaitsolution.telesoin.application.donnees.ConsulterLesDestructions;
import ca.vinaitsolution.telesoin.application.donnees.DetruireLesDonnees;
import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.application.donnees.PortesDeLaDestruction;
import ca.vinaitsolution.telesoin.application.donnees.ComptesSubsistants;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDestructions;
import ca.vinaitsolution.telesoin.domain.donnees.EffaceurDeDonnees;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Destruction des renseignements (FONC-S06, FONC-S07; Contrat 10.23.06) : instructions, effacement,
 * journal d'effacement et attestation.
 *
 * <p>L'échéance de l'organisme et la fin du contrat sont des dates du calendrier de l'établissement
 * concerné : le fuseau qu'il a fixé (DYN-05). Les ports sont réunis dans un enregistrement construit ici, non
 * en bean : la garde des modules s'applique à la couche application, et un enregistrement ne se
 * prête pas au mandataire qu'elle exigerait.
 */
@Configuration
public class ConfigurationDestruction {

    private final Horodatage horodatage;

    public ConfigurationDestruction(Clock horloge, CalendrierDesEtablissements calendrier) {
        this.horodatage = new Horodatage(horloge, UUID::randomUUID, calendrier);
    }

    @Bean
    public DetruireLesDonnees detruireLesDonnees(DepotEtablissements etablissements, DepotContrats contrats,
                                                 DepotDestructions registre, EffaceurDeDonnees effaceur,
                                                 ComptesSubsistants comptes, GererLesCles cles,
                                                 EntrepotDeDocuments documents) {
        // Contenus des pièces jointes, puis clé de l'établissement : après l'effacement de la base (ADR-0060, 0061).
        return new DetruireLesDonnees(etablissements, contrats, new PortesDeLaDestruction(registre, effaceur, comptes,
                new PortesDeLaDestruction.Hors(documents, cles)), horodatage);
    }

    @Bean
    public ConsulterLesDestructions consulterLesDestructions(DepotEtablissements etablissements,
                                                             DepotDestructions registre, EffaceurDeDonnees effaceur,
                                                             ComptesSubsistants comptes) {
        return new ConsulterLesDestructions(etablissements, new PortesDeLaDestruction(registre, effaceur, comptes),
                horodatage);
    }
}
