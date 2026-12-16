package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.plateforme.ValeursOffertes;
import ca.vinaitsolution.telesoin.application.signature.ChoixDeLaSignaturePersonnelleParParametre;
import ca.vinaitsolution.telesoin.application.signature.ChoixDeLaSignatureSurPlaceParParametre;
import ca.vinaitsolution.telesoin.application.signature.ChoixDuFournisseurParParametre;
import ca.vinaitsolution.telesoin.application.signature.ExigencesDHorodatage;
import ca.vinaitsolution.telesoin.application.signature.ExigencesDHorodatageParParametre;
import ca.vinaitsolution.telesoin.application.signature.FournisseursDeSignatureElectronique;
import ca.vinaitsolution.telesoin.application.signature.ValeursOffertesDesVoiesDeSignature;
import ca.vinaitsolution.telesoin.application.signature.VoiesDeSignatureParParametre;
import ca.vinaitsolution.telesoin.application.signature.VoiesDeSignatureRetenues;
import ca.vinaitsolution.telesoin.domain.signature.OffreDesVoiesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.UsageDeSignature;
import ca.vinaitsolution.telesoin.application.signature.RecevoirLesEvenementsDeSignature;
import ca.vinaitsolution.telesoin.application.signature.SignaturesPersonnelles;
import ca.vinaitsolution.telesoin.domain.signature.DepotEvenementsDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotSignaturesPersonnelles;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.servicerendu.SignaturesSurPlace;
import ca.vinaitsolution.telesoin.infrastructure.signature.ChoixDeLaSignaturePersonnelleParConfiguration;
import ca.vinaitsolution.telesoin.infrastructure.signature.SignaturesSurPlaceParLeFournisseur;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.AncresDHorodatage;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.AttestationsVinaSign;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.EvenementsVinaSign;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.SignaturePersonnelleVinaSign;
import ca.vinaitsolution.telesoin.application.signature.ScellementDesSignatures;
import ca.vinaitsolution.telesoin.application.signature.SignatureAuthentifieeInterne;
import ca.vinaitsolution.telesoin.domain.signature.DepotSceauxDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.infrastructure.signature.ChoixDuFournisseurParConfiguration;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.AccesVinaSign;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.HorodatageVinaSignTime;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.JetonsVinaSign;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.SignatureElectroniqueVinaSign;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

/**
 * Le sceau électronique des actes de signature (critère 4.8, ADR-0093).
 *
 * <p>La signature authentifiée interne est toujours offerte; VinaSign l'est dès que son adresse est configurée. Le
 * fournisseur qui scelle se choisit par configuration ({@code telesoin.signature-electronique.fournisseur}, et par
 * établissement {@code …par-etablissement.<code>}); un fournisseur nommé mais non configuré fait refuser le démarrage,
 * plutôt qu'échouer à la première signature.
 *
 * <p>US-636 (ADR-0242) : l'établissement retient lui-même sa voie, pour chaque usage, en paramètre (DYN-05). L'ordre
 * de résolution : le paramètre en vigueur, puis la propriété de l'établissement, puis la propriété globale, puis la
 * signature interne. Le paramètre ne propose que les voies que cette configuration offre.
 */
@Configuration
public class ConfigurationSignatureElectronique {

    static final String PREFIXE = "telesoin.signature-electronique";

    /** Les voies offertes par cette configuration : VinaSign pour sceller s'il a son adresse, et en personne s'il a
     * aussi l'origine de son interface du signataire. */
    @Bean
    public OffreDesVoiesDeSignature offreDesVoiesDeSignature(Environment environnement) {
        Binder lecteur = Binder.get(environnement);
        Set<String> sceau = acces(lecteur).isPresent() ? Set.of(SignatureElectroniqueVinaSign.FOURNISSEUR) : Set.of();
        Set<String> enPersonne = origines(lecteur).keySet();
        return OffreDesVoiesDeSignature.de(Map.of(UsageDeSignature.SCEAU, sceau,
                UsageDeSignature.PERSONNELLE, enPersonne, UsageDeSignature.SUR_PLACE, enPersonne));
    }

    @Bean
    public VoiesDeSignatureRetenues voiesDeSignatureRetenues(ParametresDEtablissement parametres,
                                                             OffreDesVoiesDeSignature offre) {
        return new VoiesDeSignatureParParametre(parametres, offre);
    }

    /** L'écran des paramètres ne propose que les voies offertes. */
    @Bean
    public ValeursOffertes valeursOffertes(OffreDesVoiesDeSignature offre) {
        return new ValeursOffertesDesVoiesDeSignature(offre);
    }

    @Bean
    public ScellementDesSignatures scellementDesSignatures(FournisseursDeSignatureElectronique fournisseurs,
                                                           DepotSceauxDeSignature sceaux,
                                                           TransactionTemplate transactions,
                                                           SignaturesPersonnelles personnelles,
                                                           DepotSignaturesPersonnelles preuves) {
        return new ScellementDesSignatures(fournisseurs, sceaux,
                travail -> transactions.executeWithoutResult(statut -> travail.run()), personnelles, preuves);
    }

    /**
     * La signature personnelle chez le fournisseur (ADR-0126) : offerte par VinaSign dès que son adresse et l'origine
     * de son interface du signataire sont configurées; exigée par établissement
     * ({@code …personnelle.par-etablissement.<code>=vinasign}). Aucun établissement nommé : rien ne change.
     */
    @Bean
    public SignaturesPersonnelles signaturesPersonnelles(Environment environnement, Clock horloge,
                                                         VoiesDeSignatureRetenues voies) {
        Binder lecteur = Binder.get(environnement);
        Optional<SignaturePersonnelleVinaSign> vinaSign = vinaSignEnPersonne(lecteur, horloge);
        Map<String, String> origines = vinaSign.map(service -> Map.of(service.fournisseur(),
                lecteur.bind(PREFIXE + ".vinasign.origine-signataire", String.class).orElse(""))).orElse(Map.of());
        ChoixDeLaSignaturePersonnelleParConfiguration configuration = choixEnPersonne(lecteur, origines);
        return new SignaturesPersonnelles(vinaSign.<List<ServiceDeSignaturePersonnelle>>map(List::of).orElse(List.of()),
                new ChoixDeLaSignaturePersonnelleParParametre(voies, configuration, configuration));
    }

    private static ChoixDeLaSignaturePersonnelleParConfiguration choixEnPersonne(Binder lecteur,
                                                                                Map<String, String> origines) {
        return new ChoixDeLaSignaturePersonnelleParConfiguration(
                lecteur.bind(PREFIXE + ".personnelle.par-etablissement", Bindable.mapOf(String.class, String.class))
                        .orElse(Map.of()),
                new NiveauDeSignature(lecteur.bind(PREFIXE + ".personnelle.niveau", String.class)
                        .orElse(NiveauDeSignature.RENFORCE.code())),
                lecteur.bind(PREFIXE + ".personnelle.niveau-par-etablissement",
                        Bindable.mapOf(String.class, String.class)).orElse(Map.of()),
                origines);
    }

    /**
     * La signature de l'usager sur place (critère 7.6, ADR-0209) : par le fournisseur de signature personnelle retenu
     * par établissement ({@code …sur-place.par-etablissement.<code>=vinasign}), au niveau d'attestation
     * {@code …sur-place.niveau} (simple par défaut : c'est l'intervenant présent qui est attesté). Aucun établissement
     * nommé : l'usager signe sur l'appareil, comme avant (ADR-0103). Un fournisseur retenu mais non configuré fait
     * refuser le démarrage.
     */
    @Bean
    public SignaturesSurPlace signaturesSurPlace(SignaturesPersonnelles personnelles, Environment environnement,
                                                 VoiesDeSignatureRetenues voies) {
        Binder lecteur = Binder.get(environnement);
        Map<String, String> origines = origines(lecteur);
        return new SignaturesSurPlaceParLeFournisseur(personnelles, new ChoixDeLaSignatureSurPlaceParParametre(voies,
                SignaturesSurPlaceParLeFournisseur.parConfiguration(lecteur.bind(PREFIXE + ".sur-place.par-etablissement",
                        Bindable.mapOf(String.class, String.class)).orElse(Map.of()), origines)), origines,
                new NiveauDeSignature(lecteur.bind(PREFIXE + ".sur-place.niveau", String.class)
                        .orElse(NiveauDeSignature.SIMPLE.code())));
    }

    /**
     * L'origine de l'interface intégrée de VinaSign, s'il est configuré pour la signature personnelle : son adresse et
     * cette origine (voir {@link #vinaSignEnPersonne}).
     */
    static Map<String, String> origines(Binder lecteur) {
        String origine = lecteur.bind(PREFIXE + ".vinasign.origine-signataire", String.class).orElse("");
        return origine.isBlank() || acces(lecteur).isEmpty() ? Map.of()
                : Map.of(SignatureElectroniqueVinaSign.FOURNISSEUR, origine);
    }

    /**
     * Les événements signés de VinaSign, s'il en a les secrets (au coffre; deux pendant une rotation). Sans secret, le
     * bean est nul et le point d'entrée répond 404 : un webhook qu'on ne sait pas authentifier n'est pas reçu.
     */
    @Bean
    public EvenementsVinaSign evenementsVinaSign(Environment environnement, Clock horloge) {
        List<String> secrets = Binder.get(environnement).bind(PREFIXE + ".vinasign.secrets-webhook",
                Bindable.listOf(String.class)).orElse(List.of()).stream().filter(secret -> !secret.isBlank()).toList();
        return secrets.isEmpty() ? null : new EvenementsVinaSign(secrets, Duration.ofMinutes(5), horloge);
    }

    @Bean
    public RecevoirLesEvenementsDeSignature recevoirLesEvenementsDeSignature(DepotSignaturesPersonnelles signatures,
                                                                             DepotEvenementsDeSignature evenements,
                                                                             TransactionTemplate transactions) {
        return new RecevoirLesEvenementsDeSignature(signatures, evenements,
                travail -> transactions.executeWithoutResult(statut -> travail.run()));
    }

    static Optional<SignaturePersonnelleVinaSign> vinaSignEnPersonne(Binder lecteur, Clock horloge) {
        String prefixe = PREFIXE + ".vinasign";
        if (lecteur.bind(prefixe + ".origine-signataire", String.class).orElse("").isBlank()) {
            return Optional.empty();
        }
        return acces(lecteur).map(acces -> {
            RestClient client = client(lecteur);
            SignatureElectroniqueVinaSign cachet = new SignatureElectroniqueVinaSign(acces,
                    new JetonsVinaSign(acces, client, horloge, UUID::randomUUID), client, horloge);
            return new SignaturePersonnelleVinaSign(acces, new JetonsVinaSign(acces, client, horloge, UUID::randomUUID,
                    SignaturePersonnelleVinaSign.PORTEES), new AttestationsVinaSign(acces, horloge, UUID::randomUUID),
                    cachet, client, horloge, new SignaturePersonnelleVinaSign.Reglages(
                    lecteur.bind(prefixe + ".type-signataire", String.class).orElse("utilisateur-application"),
                    Duration.ofMinutes(lecteur.bind(prefixe + ".duree-enveloppe-minutes", Integer.class).orElse(60))));
        });
    }

    /**
     * Le registre des fournisseurs, partagé par le sceau des actes de signature (ADR-0093) et celui des signatures de
     * l'usager qui confirment un service (ADR-0103) : un seul choix de fournisseur par établissement.
     */
    /** Le manifeste des archives d'export scellé par le même fournisseur que les actes (ADR-0113). */
    @Bean
    public ca.vinaitsolution.telesoin.domain.signature.ScellementDesArchives scellementDesArchives(
            FournisseursDeSignatureElectronique fournisseurs) {
        return new ca.vinaitsolution.telesoin.application.signature.ScellementDesArchivesParLeFournisseur(fournisseurs);
    }

    @Bean
    public FournisseursDeSignatureElectronique fournisseursDeSignatureElectronique(Environment environnement,
                                                                                 Clock horloge,
                                                                                 VoiesDeSignatureRetenues voies,
                                                                                 ExigencesDHorodatage exigences) {
        Binder lecteur = Binder.get(environnement);
        List<ServiceDeSignatureElectronique> offerts = new ArrayList<>(List.of(new SignatureAuthentifieeInterne(horloge)));
        vinaSign(lecteur, horloge).ifPresent(offerts::add);
        String parDefaut = lecteur.bind(PREFIXE + ".fournisseur", String.class)
                .orElse(SignatureAuthentifieeInterne.FOURNISSEUR);
        Map<String, String> parEtablissement = lecteur.bind(PREFIXE + ".par-etablissement",
                Bindable.mapOf(String.class, String.class)).orElse(Map.of());
        exigerDesFournisseursOfferts(offerts, parDefaut, parEtablissement);
        return new FournisseursDeSignatureElectronique(offerts, new ChoixDuFournisseurParParametre(voies,
                new ChoixDuFournisseurParConfiguration(parDefaut, parEtablissement)),
                new FournisseursDeSignatureElectronique.AutoriteDHorodatage(exigences, vinaSignTime(lecteur, horloge)));
    }

    /** L'horodatage exigé de chaque document signé, en paramètre de l'établissement (US-653, ADR-0273). */
    @Bean
    public ExigencesDHorodatage exigencesDHorodatage(ParametresDEtablissement parametres) {
        return new ExigencesDHorodatageParParametre(parametres);
    }

    /**
     * L'autorité d'horodatage VinaSign Time (US-653) : offerte si VinaSign a son adresse et si les certificats des
     * autorités acceptées sont déclarés ({@code …vinasign.ancres-horodatage}); sans eux, un jeton ne se vérifierait pas.
     */
    static Optional<ServiceDeSignatureElectronique> vinaSignTime(Binder lecteur, Clock horloge) {
        String ancres = lecteur.bind(PREFIXE + ".vinasign.ancres-horodatage", String.class).orElse("");
        if (ancres.isBlank()) {
            return Optional.empty();
        }
        return acces(lecteur).map(acces -> {
            RestClient client = client(lecteur);
            return new HorodatageVinaSignTime(acces, new JetonsVinaSign(acces, client, horloge, UUID::randomUUID,
                    HorodatageVinaSignTime.PORTEE), AncresDHorodatage.dePem(ancres), client, horloge);
        });
    }

    static Optional<ServiceDeSignatureElectronique> vinaSign(Binder lecteur, Clock horloge) {
        return acces(lecteur).map(acces -> {
            RestClient client = client(lecteur);
            return new SignatureElectroniqueVinaSign(acces,
                    new JetonsVinaSign(acces, client, horloge, UUID::randomUUID), client, horloge);
        });
    }

    private static Optional<AccesVinaSign> acces(Binder lecteur) {
        String prefixe = PREFIXE + ".vinasign";
        Optional<String> serveur = lecteur.bind(prefixe + ".serveur", String.class).map(Optional::of).orElse(Optional.empty())
                .filter(valeur -> !valeur.isBlank());
        return serveur.map(adresse -> new AccesVinaSign(URI.create(adresse),
                lecteur.bind(prefixe + ".emetteur", String.class).orElse(""),
                lecteur.bind(prefixe + ".client-id", String.class).orElse(""),
                AccesVinaSign.clePrivee(lecteur.bind(prefixe + ".cle-privee", String.class).orElse("")),
                lecteur.bind(prefixe + ".kid", String.class).map(Optional::of).orElse(Optional.empty())));
    }

    private static RestClient client(Binder lecteur) {
        Duration delai = Duration.ofSeconds(lecteur.bind(PREFIXE + ".vinasign.delai-secondes", Integer.class).orElse(20));
        SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout((int) delai.toMillis());
        fabrique.setReadTimeout((int) delai.toMillis());
        return RestClient.builder().requestFactory(fabrique).build();
    }

    static void exigerDesFournisseursOfferts(List<ServiceDeSignatureElectronique> offerts, String parDefaut,
                                             Map<String, String> parEtablissement) {
        Set<String> nommes = new HashSet<>(parEtablissement.values());
        nommes.add(parDefaut);
        nommes.removeAll(offerts.stream().map(ServiceDeSignatureElectronique::fournisseur).toList());
        if (!nommes.isEmpty()) {
            throw new IllegalStateException("Fournisseur de signature nommé mais non configuré : %s. VinaSign exige "
                    .formatted(nommes) + PREFIXE + ".vinasign.serveur (ADR-0093).");
        }
    }
}
