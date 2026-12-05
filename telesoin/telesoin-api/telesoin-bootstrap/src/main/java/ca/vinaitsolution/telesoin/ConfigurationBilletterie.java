package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.billetterie.ConsulterLeRapportDuSoutien;
import ca.vinaitsolution.telesoin.application.billetterie.DemanderDuSoutien;
import ca.vinaitsolution.telesoin.application.billetterie.OuvrirLesDemandesDesIncidents;
import ca.vinaitsolution.telesoin.application.billetterie.PortesDeLaBilletterie;
import ca.vinaitsolution.telesoin.application.billetterie.TraiterLesDemandesDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.Billetterie;
import ca.vinaitsolution.telesoin.domain.billetterie.SuiviDesBillets;
import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.infrastructure.billetterie.ReglesDuSoutienParametrees;
import java.time.Clock;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Billetterie du soutien (Devis 14.1, 14.2, 13.8; ADR-0105) : demandes de l'établissement, traitement par le soutien
 * de la plateforme, rapport des délais, et demandes ouvertes par la supervision. Les règles (heures de soutien,
 * cibles) sont des réglages de la plateforme ({@code telesoin.billetterie.*}, {@code application.yml}); les jours
 * fériés, la liste que l'exploitation tient (ADR-0192).
 *
 * <p>La billetterie tenue par Télésoin est la réalisation par défaut des ports {@link Billetterie} et
 * {@link SuiviDesBillets}; l'outil de billetterie de l'organisme s'y substituerait par un autre adaptateur, sans
 * toucher aux cas d'utilisation (ADR-0105, « Adaptateur externe »).
 */
@Configuration
public class ConfigurationBilletterie {

    /* Pas un bean : un enregistrement ne se laisse pas envelopper par les aspects, comme PortesDuSoutien. */
    private final PortesDeLaBilletterie portes;

    public ConfigurationBilletterie(Billetterie billetterie, SuiviDesBillets suivi, Environment reglages,
                                    Clock horloge, @Value("${telesoin.fuseau-horaire:America/Toronto}") ZoneId fuseau,
                                    JoursFeries feries) {
        this.portes = new PortesDeLaBilletterie(billetterie, suivi,
                ReglesDuSoutienParametrees.lire(reglages::getProperty, fuseau, feries), horloge, UUID::randomUUID);
    }

    @Bean
    public DemanderDuSoutien demanderDuSoutien() {
        return new DemanderDuSoutien(portes);
    }

    @Bean
    public TraiterLesDemandesDeSoutien traiterLesDemandesDeSoutien() {
        return new TraiterLesDemandesDeSoutien(portes);
    }

    @Bean
    public ConsulterLeRapportDuSoutien consulterLeRapportDuSoutien() {
        return new ConsulterLeRapportDuSoutien(portes);
    }

    @Bean
    public OuvrirLesDemandesDesIncidents ouvrirLesDemandesDesIncidents() {
        return new OuvrirLesDemandesDesIncidents(portes);
    }
}
