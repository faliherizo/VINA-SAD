package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.intervention.DefinirLesGabaritsDeNotes;
import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.intervention.LectureDesBrouillonsATerminer;
import ca.vinaitsolution.telesoin.application.intervention.LireMesBrouillons;
import ca.vinaitsolution.telesoin.application.intervention.RedigerUneNote;
import ca.vinaitsolution.telesoin.application.intervention.VersionsDesGabaritsDeNotes;
import ca.vinaitsolution.telesoin.application.questionnaire.CiblerUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.SituationsDeSaisie;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.intervention.DepotBrouillonsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotGabaritsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotRetraitsDeGabarits;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Rédaction progressive des notes d'intervention et gabarits ciblés (lot D4, critères 4.5 et 4.9 du Devis,
 * ADR-0057) : le brouillon passe par les règles de la consignation pour s'inscrire, et les gabarits par la
 * lecture de la situation et la vérification des codes des formulaires (ADR-0032).
 */
@Configuration
public class ConfigurationNotesProgressives {

    @Bean
    public RedigerUneNote redigerUneNote(DepotBrouillonsDeNotes brouillons, DepotGabaritsDeNotes gabarits,
                                         DepotRetraitsDeGabarits retraits, SituationsDeSaisie situations,
                                         PorteeDuDossier porteeDuDossier, DocumenterUneIntervention documenter,
                                         Clock horloge) {
        return new RedigerUneNote(new RedigerUneNote.Ports(brouillons, gabarits, retraits, situations,
                porteeDuDossier), documenter, UUID::randomUUID, horloge);
    }

    /** Liste, versions et retrait daté des gabarits de notes (US-615, critère 4.10, ADR-0219). */
    @Bean
    public VersionsDesGabaritsDeNotes versionsDesGabaritsDeNotes(DepotGabaritsDeNotes gabarits,
                                                                 DepotRetraitsDeGabarits retraits, Clock horloge) {
        return new VersionsDesGabaritsDeNotes(gabarits, retraits, horloge);
    }

    @Bean
    public DefinirLesGabaritsDeNotes definirLesGabaritsDeNotes(DepotGabaritsDeNotes gabarits,
                                                               CiblerUnFormulaire ciblage,
                                                               ConsulterLesReferentiels referentiels, Clock horloge) {
        return new DefinirLesGabaritsDeNotes(gabarits, ciblage, referentiels, UUID::randomUUID, horloge);
    }

    /** Mes brouillons à terminer, tous usagers confondus : la carte « À terminer » de l'accueil (US-573, Q-E01-1). */
    @Bean
    public LireMesBrouillons lireMesBrouillons(LectureDesBrouillonsATerminer lecture, PorteeDuDossier porteeDuDossier) {
        return new LireMesBrouillons(lecture, porteeDuDossier);
    }
}
