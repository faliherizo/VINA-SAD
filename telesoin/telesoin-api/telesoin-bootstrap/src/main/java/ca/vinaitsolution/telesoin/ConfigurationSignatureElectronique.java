package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.signature.FournisseursDeSignatureElectronique;
import ca.vinaitsolution.telesoin.application.signature.ScellementDesSignatures;
import ca.vinaitsolution.telesoin.application.signature.SignatureAuthentifieeInterne;
import ca.vinaitsolution.telesoin.domain.signature.DepotSceauxDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.infrastructure.signature.ChoixDuFournisseurParConfiguration;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.AccesVinaSign;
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
 */
@Configuration
public class ConfigurationSignatureElectronique {

    static final String PREFIXE = "telesoin.signature-electronique";

    @Bean
    public ScellementDesSignatures scellementDesSignatures(FournisseursDeSignatureElectronique fournisseurs,
                                                           DepotSceauxDeSignature sceaux,
                                                           TransactionTemplate transactions) {
        return new ScellementDesSignatures(fournisseurs, sceaux,
                travail -> transactions.executeWithoutResult(statut -> travail.run()));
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
                                                                                 Clock horloge) {
        Binder lecteur = Binder.get(environnement);
        List<ServiceDeSignatureElectronique> offerts = new ArrayList<>(List.of(new SignatureAuthentifieeInterne(horloge)));
        vinaSign(lecteur, horloge).ifPresent(offerts::add);
        String parDefaut = lecteur.bind(PREFIXE + ".fournisseur", String.class)
                .orElse(SignatureAuthentifieeInterne.FOURNISSEUR);
        Map<String, String> parEtablissement = lecteur.bind(PREFIXE + ".par-etablissement",
                Bindable.mapOf(String.class, String.class)).orElse(Map.of());
        exigerDesFournisseursOfferts(offerts, parDefaut, parEtablissement);
        return new FournisseursDeSignatureElectronique(offerts,
                new ChoixDuFournisseurParConfiguration(parDefaut, parEtablissement));
    }

    static Optional<ServiceDeSignatureElectronique> vinaSign(Binder lecteur, Clock horloge) {
        String prefixe = PREFIXE + ".vinasign";
        Optional<String> serveur = lecteur.bind(prefixe + ".serveur", String.class).map(Optional::of).orElse(Optional.empty())
                .filter(valeur -> !valeur.isBlank());
        if (serveur.isEmpty()) {
            return Optional.empty();
        }
        AccesVinaSign acces = new AccesVinaSign(URI.create(serveur.get()),
                lecteur.bind(prefixe + ".emetteur", String.class).orElse(""),
                lecteur.bind(prefixe + ".client-id", String.class).orElse(""),
                AccesVinaSign.clePrivee(lecteur.bind(prefixe + ".cle-privee", String.class).orElse("")),
                lecteur.bind(prefixe + ".kid", String.class).map(Optional::of).orElse(Optional.empty()));
        Duration delai = Duration.ofSeconds(lecteur.bind(prefixe + ".delai-secondes", Integer.class).orElse(20));
        SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout((int) delai.toMillis());
        fabrique.setReadTimeout((int) delai.toMillis());
        RestClient client = RestClient.builder().requestFactory(fabrique).build();
        return Optional.of(new SignatureElectroniqueVinaSign(acces,
                new JetonsVinaSign(acces, client, horloge, UUID::randomUUID), client, horloge));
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
