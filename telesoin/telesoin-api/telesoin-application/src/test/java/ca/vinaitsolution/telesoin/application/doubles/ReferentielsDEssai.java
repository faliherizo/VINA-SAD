package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.referentiel.ChargementDesReferentiels;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.SignesVitaux;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.referentiel.CatalogueDesReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.DepotReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.SaisieDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Référentiels d'essai pour les cas d'utilisation qui en consomment (DYN-03) : le type des
 * interventions, semé comme en production, dans un dépôt en mémoire fidèle au contrat — il ne
 * retire jamais rien.
 */
public final class ReferentielsDEssai implements DepotReferentiels {

    private final Map<String, Map<UUID, ValeurDeReferentiel>> lignes = new HashMap<>();
    private final ChargementDesReferentiels chargement;
    private final ConsulterLesReferentiels consultation;

    public ReferentielsDEssai() {
        CatalogueDesModules modules = CatalogueDesModules.constituer(List.of(
                DescripteurDeModule.declarer("dossier-sante", "1", Set.of(), Set.of("intervention"), true)
                        .avecReferentiels(NoteIntervention.REFERENTIEL_DU_TYPE, LigneDeMedication.REFERENTIEL_DE_LA_VOIE,
                                Consultation.REFERENTIEL_DU_TYPE, SignesVitaux.REFERENTIEL_DE_LA_VOIE),
                DescripteurDeModule.declarer("communication", "1", Set.of(), Set.of("communication"), false)
                        .avecReferentiels(SessionAppel.REFERENTIEL_DE_LA_NATURE)));
        TypeDeReferentiel types = TypeDeReferentiel.declarer(NoteIntervention.REFERENTIEL_DU_TYPE, "dossier-sante")
                .valeurs(SemenceDeValeur.de("APPEL_TELEPHONIQUE", "Appel téléphonique"),
                        SemenceDeValeur.de("ENSEIGNEMENT", "Enseignement"));
        AtomicLong compteur = new AtomicLong();
        TypeDeReferentiel voies = TypeDeReferentiel.declarer(LigneDeMedication.REFERENTIEL_DE_LA_VOIE, "dossier-sante")
                .valeurs(SemenceDeValeur.de("ORALE", "Voie orale"), SemenceDeValeur.de("INHALEE", "Voie inhalée"));
        TypeDeReferentiel consultations = TypeDeReferentiel.declarer(Consultation.REFERENTIEL_DU_TYPE, "dossier-sante")
                .valeurs(SemenceDeValeur.de("TELECONSULTATION", "Téléconsultation"),
                        SemenceDeValeur.de("APPEL_DE_SUIVI", "Appel de suivi"));
        TypeDeReferentiel temperatures = TypeDeReferentiel.declarer(SignesVitaux.REFERENTIEL_DE_LA_VOIE, "dossier-sante")
                .valeurs(SemenceDeValeur.de("AXILLAIRE", "Axillaire"), SemenceDeValeur.de("BUCCALE", "Buccale"));
        // Les attributs comme en production : c'est l'attribut, non le code, que les cas d'utilisation lisent.
        TypeDeReferentiel natures = TypeDeReferentiel.declarer(SessionAppel.REFERENTIEL_DE_LA_NATURE, "communication")
                .attribut(ChampDeConfiguration.booleen(SessionAppel.ATTRIBUT_RESERVEE_A_L_EQUIPE, true))
                .valeurs(SemenceDeValeur.de("SUIVI_PROGRAMME", "Suivi programmé")
                                .avec(SessionAppel.ATTRIBUT_RESERVEE_A_L_EQUIPE, "true"),
                        SemenceDeValeur.de("DEMANDE_DE_LUSAGER", "Demande de l'usager")
                                .avec(SessionAppel.ATTRIBUT_RESERVEE_A_L_EQUIPE, "false"));
        chargement = new ChargementDesReferentiels(CatalogueDesReferentiels.constituer(modules,
                List.of(types, voies, consultations, temperatures, natures)),
                this, () -> new UUID(0xA, compteur.incrementAndGet()));
        DepotModulesDuTenant aucunModule = new DepotModulesDuTenant() {
            @Override
            public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
                return ModulesDuTenant.aucun(etablissement);
            }

            @Override
            public void enregistrer(ModulesDuTenant modulesDuTenant) {
                throw new UnsupportedOperationException();
            }
        };
        consultation = new ConsulterLesReferentiels(chargement,
                new GardeDesModules(modules, aucunModule, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)));
    }

    public ConsulterLesReferentiels consultation() {
        return consultation;
    }

    /** Identifiant de la valeur de ce code, semée à la première lecture. */
    public UUID typeDIntervention(IdentifiantEtablissement etablissement, String code) {
        return chargement.charger(etablissement, NoteIntervention.REFERENTIEL_DU_TYPE).parCode(code)
                .orElseThrow().id().valeur();
    }

    /** Identifiant de la valeur de ce code dans ce référentiel, semée à la première lecture. */
    public UUID valeur(IdentifiantEtablissement etablissement, String type, String code) {
        return chargement.charger(etablissement, type).parCode(code).orElseThrow().id().valeur();
    }

    /** Identifiant de la voie d'administration de ce code, semée à la première lecture. */
    public UUID voie(IdentifiantEtablissement etablissement, String code) {
        return chargement.charger(etablissement, LigneDeMedication.REFERENTIEL_DE_LA_VOIE).parCode(code)
                .orElseThrow().id().valeur();
    }

    /** Ajoute une valeur, comme le ferait l'administration de l'établissement; rend son identifiant. */
    public UUID ajouter(IdentifiantEtablissement etablissement, String type, String code,
                        Map<String, String> attributs) {
        UUID id = chargement.nouvelIdentifiant();
        Referentiel referentiel = chargement.charger(etablissement, type);
        enregistrer(referentiel.ajouter(new IdentifiantValeur(id),
                new SaisieDeValeur(code, Libelles.francais(code), attributs, null, null), Optional.empty()));
        return id;
    }

    /** Désactive une valeur de ce référentiel, comme le ferait l'administration de l'établissement. */
    public void desactiver(IdentifiantEtablissement etablissement, String type, UUID id) {
        enregistrer(chargement.charger(etablissement, type).desactiver(new IdentifiantValeur(id)));
    }

    /** Désactive une valeur, comme le ferait l'administration de l'établissement. */
    public void desactiver(IdentifiantEtablissement etablissement, UUID id) {
        Referentiel referentiel = chargement.charger(etablissement, NoteIntervention.REFERENTIEL_DU_TYPE);
        enregistrer(referentiel.desactiver(new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(id)));
    }

    @Override
    public List<ValeurDeReferentiel> valeurs(IdentifiantEtablissement etablissement, String type) {
        return List.copyOf(lignes.getOrDefault(etablissement.code() + "/" + type, Map.of()).values());
    }

    @Override
    public void enregistrer(Referentiel referentiel) {
        Map<UUID, ValeurDeReferentiel> parId = lignes.computeIfAbsent(
                referentiel.etablissement().code() + "/" + referentiel.type().cle(), cle -> new HashMap<>());
        referentiel.valeurs().forEach(valeur -> parId.put(valeur.id().valeur(), valeur));
    }
}
