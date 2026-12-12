package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.donnees.AccuserReceptionDeFinDeContrat;
import ca.vinaitsolution.telesoin.application.donnees.ConduireLaFinDeContrat;
import ca.vinaitsolution.telesoin.application.donnees.ExporterLesDonnees;
import ca.vinaitsolution.telesoin.application.donnees.GererLaCleDuDestinataire;
import ca.vinaitsolution.telesoin.application.donnees.GererLesDemandesDeTransmission;
import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.application.donnees.ProductionPourLeDestinataire;
import ca.vinaitsolution.telesoin.application.identite.PoserLesPairesDeBase;
import ca.vinaitsolution.telesoin.application.tenant.GererLesEtablissements;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffreurDArchive;
import ca.vinaitsolution.telesoin.domain.donnees.DepotClesDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDemandesDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.DepotFinsDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.DepotPaquetsDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.LecteurDeClePublique;
import ca.vinaitsolution.telesoin.domain.donnees.ProducteurDePaquet;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.infrastructure.donnees.ChiffreurOpenPgp;
import ca.vinaitsolution.telesoin.infrastructure.donnees.LecteurDeClePubliqueOpenPgp;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Données de l'établissement (FONC-S03, FONC-S04, FONC-T07) : export complet et registre des
 * demandes de transmission; extraction de fin de contrat (FONC-S05), et le registre des
 * établissements dont la clôture l'engage.
 *
 * <p>Le délai fixé par l'organisme est une date du calendrier de l'établissement (DYN-05) : une
 * remise faite le soir de l'échéance, à l'heure de l'établissement, est dans le délai.
 *
 * <p>L'horodatage n'est pas un bean : la garde des modules s'applique à toute la couche
 * application, et un enregistrement Java ne se prête pas au mandataire qu'elle exigerait.
 */
@Configuration
public class ConfigurationDonneesDeLEtablissement {

    private final Horodatage horodatage;
    private final Clock horloge;

    public ConfigurationDonneesDeLEtablissement(Clock horloge, CalendrierDesEtablissements calendrier) {
        this.horloge = horloge;
        this.horodatage = new Horodatage(horloge, UUID::randomUUID, calendrier);
    }

    /** Chiffrement OpenPGP de l'archive pour la clé du destinataire (ADR-0083); aléatoire du système. */
    @Bean
    public ChiffreurDArchive chiffreurDArchive() {
        return new ChiffreurOpenPgp(new SecureRandom(), horloge);
    }

    @Bean
    public LecteurDeClePublique lecteurDeClePublique() {
        return new LecteurDeClePubliqueOpenPgp(horloge);
    }

    @Bean
    public GererLaCleDuDestinataire gererLaCleDuDestinataire(LecteurDeClePublique lecteur,
                                                             DepotClesDuDestinataire cles) {
        return new GererLaCleDuDestinataire(lecteur, cles, horodatage);
    }

    /*
     * La production pour le destinataire n'est pas un bean : elle n'a pas de contexte d'autorisation à garder, et
     * chaque cas d'utilisation qui produit un paquet reçoit la sienne, sans état.
     */
    @Bean
    public ExporterLesDonnees exporterLesDonnees(ProducteurDePaquet producteur, DepotPaquetsDeDonnees paquets,
                                                 DepotDemandesDeTransmission demandes, DepotClesDuDestinataire cles,
                                                 ChiffreurDArchive chiffreur) {
        return new ExporterLesDonnees(new ProductionPourLeDestinataire(producteur, cles, chiffreur), paquets, demandes,
                horodatage);
    }

    @Bean
    public GererLesDemandesDeTransmission gererLesDemandesDeTransmission(DepotDemandesDeTransmission demandes) {
        return new GererLesDemandesDeTransmission(demandes, horodatage);
    }

    /** Ici et non avec les autres cas d'utilisation : l'échéance de fin de contrat se lit au calendrier. */
    @Bean
    public GererLesEtablissements gererLesEtablissements(DepotEtablissements depot, DepotFinsDeContrat finsDeContrat,
                                                         DepotContrats contrats,
                                                         PoserLesPairesDeBase pairesDeBase) {
        // US-627 (ADR-0237) : l'établissement inscrit reçoit les paires de base de la séparation des tâches.
        return new GererLesEtablissements(depot, finsDeContrat, contrats, horodatage.calendrier(), pairesDeBase);
    }

    @Bean
    public ConduireLaFinDeContrat conduireLaFinDeContrat(ProducteurDePaquet producteur, DepotPaquetsDeDonnees paquets,
                                                         DepotFinsDeContrat finsDeContrat, DepotClesDuDestinataire cles,
                                                         ChiffreurDArchive chiffreur) {
        return new ConduireLaFinDeContrat(new ProductionPourLeDestinataire(producteur, cles, chiffreur), paquets,
                finsDeContrat, horodatage);
    }

    @Bean
    public AccuserReceptionDeFinDeContrat accuserReceptionDeFinDeContrat(DepotFinsDeContrat finsDeContrat) {
        return new AccuserReceptionDeFinDeContrat(finsDeContrat, horodatage);
    }
}
