package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.application.journal.PeriodeDuJournal;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.soutien.AgirSousAccesDeSoutien;
import ca.vinaitsolution.telesoin.application.soutien.DeciderDesAccesDeSoutien;
import ca.vinaitsolution.telesoin.application.soutien.DemanderUnAccesDeSoutien;
import ca.vinaitsolution.telesoin.application.soutien.PortesDuSoutien;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.soutien.DepotAccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.RegistreDesActesDeSoutien;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Accès de soutien encadré (critère 16.7 du Devis, ADR-0037).
 *
 * <p>Comme pour la conservation, les ports sont réunis dans un enregistrement construit ici, non en bean :
 * la garde des modules s'applique à la couche application, et un enregistrement ne se prête pas au
 * mandataire qu'elle exigerait.
 */
@Configuration
public class ConfigurationSoutien {

    private final PortesDuSoutien portes;
    private final ParametresDEtablissement parametres;
    private final Clock horloge;

    public ConfigurationSoutien(DepotAccesDeSoutien acces, RegistreDesActesDeSoutien actes,
                                DepotEtablissements etablissements, ParametresDEtablissement parametres,
                                Clock horloge) {
        this.portes = new PortesDuSoutien(acces, actes, etablissements, parametres,
                new Horodatage(horloge, UUID::randomUUID, parametres));
        this.parametres = parametres;
        this.horloge = horloge;
    }

    @Bean
    public DemanderUnAccesDeSoutien demanderUnAccesDeSoutien() {
        return new DemanderUnAccesDeSoutien(portes);
    }

    @Bean
    public DeciderDesAccesDeSoutien deciderDesAccesDeSoutien() {
        return new DeciderDesAccesDeSoutien(portes);
    }

    @Bean
    public AgirSousAccesDeSoutien agirSousAccesDeSoutien(GardeDesModules garde, DepotJournal journal) {
        return new AgirSousAccesDeSoutien(portes, garde, journal, new PeriodeDuJournal(parametres, horloge));
    }
}
