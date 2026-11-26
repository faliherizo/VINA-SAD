package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.application.interfacage.EchangesDInterfaceAuJournal;
import ca.vinaitsolution.telesoin.application.interfacage.GererLesChangementsDeSituation;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.infrastructure.persistance.DepotMessagesDInterfaceJdbc;
import ca.vinaitsolution.telesoin.application.interfacage.InterrogerLIndexPatient;
import ca.vinaitsolution.telesoin.application.interfacage.MoteurHl7;
import ca.vinaitsolution.telesoin.application.interfacage.RecevoirDICLSC;
import ca.vinaitsolution.telesoin.application.interfacage.TraiterLesFaitsDICLSC;
import ca.vinaitsolution.telesoin.application.interfacage.SignalerLesChangementsDeSituation;
import ca.vinaitsolution.telesoin.application.interfacage.SynchroniserAvecLIndexPatient;
import ca.vinaitsolution.telesoin.application.interfacage.SuivreLesInterfaces;
import ca.vinaitsolution.telesoin.application.interfacage.TransmettreAICLSC;
import ca.vinaitsolution.telesoin.application.interfacage.TransmettreAuDci;
import ca.vinaitsolution.telesoin.application.planification.SuspendreLesServices;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.interfacage.AccuseHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDAccuse;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.CompteurDesInterfaces;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotChangementsDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotDeFichiers;
import ca.vinaitsolution.telesoin.domain.interfacage.EmetteurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesDCI;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.IndexPatientIndisponible;
import ca.vinaitsolution.telesoin.domain.interfacage.RefusHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotFaitsICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.SourceDeFichiers;
import ca.vinaitsolution.telesoin.domain.interfacage.ReglesDesSituations;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.DepotDeFichiersIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.SourceDeFichiersSftp;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.DepotDeFichiersSftp;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.EcouteurMllp;
import ca.vinaitsolution.telesoin.infrastructure.interfacage.EmetteurMllp;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.net.ServerSocketFactory;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.SmartLifecycle;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;

/**
 * Le moteur d'interface HL7 v2 et ses flux (critères 19.3 à 19.6, 19.12 et 5.4, ADR-0063). Les flux sont des réglages
 * de l'installation ({@code telesoin.interfaces.hl7.flux}) : code, établissement, port, applications émettrices
 * autorisées, jeu de caractères. L'écoute MLLP ne s'ouvre que si {@code telesoin.interfaces.hl7.ecoute} est vrai; avec
 * un magasin de clés, elle est chiffrée (TLS).
 */
@Configuration
public class ConfigurationDesInterfaces {

    /** Paramètre du module : heures sans message au-delà desquelles un flux alerte. */
    public static final String SILENCE_ADMIS = "silenceAdmisHeures";
    static final CleDeModule MODULE = new CleDeModule("interfaces");

    /** Un flux tel que l'installation le déclare. */
    public record DeclarationDeFlux(String code, String etablissement, int port, List<String> sources,
                                    String encodage, String traitement) {

        FluxHl7 flux() {
            return new FluxHl7(code, new IdentifiantEtablissement(etablissement), Set.copyOf(sources), traitement);
        }

        Charset jeuDeCaracteres() {
            return encodage == null || encodage.isBlank() ? java.nio.charset.StandardCharsets.UTF_8
                    : Charset.forName(encodage);
        }
    }

    @Bean
    public List<DeclarationDeFlux> declarationsDeFlux(Environment environnement) {
        return Binder.get(environnement).bind("telesoin.interfaces.hl7.flux",
                Bindable.listOf(DeclarationDeFlux.class)).orElse(List.of());
    }

    /**
     * Le journal d'interface (19.14) dont chaque échange est versé aussi au journal d'utilisation de l'établissement,
     * s'il le règle — vrai par défaut (Devis 16.13 et 18.13, ADR-0135).
     */
    @Bean
    @Primary
    public DepotMessagesDInterface echangesDInterfaceAuJournal(DepotMessagesDInterfaceJdbc journalDInterface,
                                                               DepotJournal journal,
                                                               ParametresDEtablissement parametres) {
        return new EchangesDInterfaceAuJournal(journalDInterface, journal,
                etablissement -> consignerAuJournalDUtilisation(parametres, etablissement), UUID::randomUUID);
    }

    static boolean consignerAuJournalDUtilisation(ParametresDEtablissement parametres,
                                                  IdentifiantEtablissement etablissement) {
        return parametres.enVigueur(etablissement, MODULE.valeur()).valeur(EchangesDInterfaceAuJournal.PARAMETRE)
                .map(Boolean::parseBoolean).orElse(true);
    }

    @Bean
    public CompteurDesInterfaces compteurDesInterfaces(MeterRegistry registre) {
        return new CompteurDesInterfacesMicrometer(registre);
    }

    @Bean
    public SignalerLesChangementsDeSituation signalerLesChangementsDeSituation(
            DepotChangementsDeSituation changements, DepotFichesUsager fiches, ConsulterLesReferentiels referentiels,
            ParametresDEtablissement parametres) {
        return new SignalerLesChangementsDeSituation(new SignalerLesChangementsDeSituation.Registres(changements,
                fiches::porteurDeLIdentifiant, etablissement -> referentiels.referentiel(etablissement,
                        ReferentielsDeLaFiche.SYSTEME_SOURCE).valeurs()),
                new SignalerLesChangementsDeSituation.Reglages(etablissement -> ReglesDesSituations.depuis(
                        cle -> parametres.enVigueur(etablissement, MODULE.valeur()).valeur(cle)), parametres::fuseau),
                UUID::randomUUID);
    }

    /** L'index patient maître (critères 3.1, 19.7 et 19.9, ADR-0065), sur les flux dont le traitement le nomme. */
    @Bean
    public SynchroniserAvecLIndexPatient synchroniserAvecLIndexPatient(
            DepotUsagers usagers, DepotFichesUsager fiches,
            ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche historique,
            ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers doublons,
            ConsulterLesReferentiels referentiels) {
        return new SynchroniserAvecLIndexPatient(new SynchroniserAvecLIndexPatient.Registres(usagers, fiches, historique,
                doublons), etablissement -> referentiels.referentiel(etablissement,
                ReferentielsDeLaFiche.SYSTEME_SOURCE).valeurs(), UUID::randomUUID);
    }

    @Bean
    public MoteurHl7 moteurHl7(DepotMessagesDInterface depot, ChiffrementDesDonnees chiffrement,
                               TransactionUnique transaction, CompteurDesInterfaces compteur,
                               SignalerLesChangementsDeSituation situations, SynchroniserAvecLIndexPatient index,
                               Garde garde, Clock horloge) {
        return new MoteurHl7(new MoteurHl7.Journal(depot, chiffrement, transaction, compteur),
                new MoteurHl7.Traitements(List.of(situations, index), garde::actif, garde.parametres()::fuseau), horloge,
                UUID::randomUUID);
    }

    /** Le module actif pour un établissement, et le fuseau de chacun : ce que le moteur demande à la plateforme. */
    public record Garde(GardeDesModules modules, ParametresDEtablissement parametres) {

        boolean actif(IdentifiantEtablissement etablissement) {
            return modules.estActif(ContexteAutorisation.systeme(etablissement), MODULE);
        }
    }

    @Bean
    public Garde gardeDesInterfaces(GardeDesModules modules, ParametresDEtablissement parametres) {
        return new Garde(modules, parametres);
    }

    @Bean
    public SuivreLesInterfaces suivreLesInterfaces(DepotMessagesDInterface depot, ChiffrementDesDonnees chiffrement,
                                                   List<DeclarationDeFlux> declarations,
                                                   ParametresDEtablissement parametres, MoteurHl7 moteur,
                                                   Sortants sortants, Clock horloge) {
        return new SuivreLesInterfaces(new SuivreLesInterfaces.Sources(depot, chiffrement,
                declarations.stream().map(DeclarationDeFlux::flux).toList(),
                etablissement -> parametres.enVigueur(etablissement, MODULE.valeur()).entier(SILENCE_ADMIS),
                sortants.parFlux()), moteur, horloge);
    }

    /** Les flux sortants dont un message se reprend depuis le suivi des interfaces. */
    public record Sortants(java.util.Map<String, SuivreLesInterfaces.RepriseSortante> parFlux) {
    }

    @Bean
    public Sortants sortantsDesInterfaces(TransmettreAICLSC transmettre, TransmettreAuDci verser,
                                          InterrogerLIndexPatient interroger, RecevoirDICLSC recevoir) {
        return new Sortants(java.util.Map.of(TransmettreAICLSC.FLUX, transmettre, TransmettreAuDci.FLUX, verser,
                InterrogerLIndexPatient.FLUX, interroger, RecevoirDICLSC.FLUX, recevoir));
    }

    /**
     * Le répertoire où I-CLSC dépose ses lots (critère 19.8, ADR-0112), sur le même serveur et avec les mêmes accès
     * que le dépôt; sans hôte, rien n'est reçu.
     */
    @Bean
    public SourceDeFichiers sourceDeFichiersICLSC(@Value("${telesoin.interfaces.iclsc.hote:}") String hote,
                                                @Value("${telesoin.interfaces.iclsc.port:22}") int port,
                                                @Value("${telesoin.interfaces.iclsc.utilisateur:}") String utilisateur,
                                                @Value("${telesoin.interfaces.iclsc.cle-privee:}") String clePrivee,
                                                @Value("${telesoin.interfaces.iclsc.mot-de-passe:}") String motDePasse,
                                                @Value("${telesoin.interfaces.iclsc.empreinte-hote:}") String empreinte,
                                                @Value("${telesoin.interfaces.iclsc.repertoire-entrant:./sortant}")
                                                String repertoire) {
        if (hote.isBlank()) {
            return SourceDeFichiersSftp.aucune();
        }
        return new SourceDeFichiersSftp(new DepotDeFichiersSftp.Acces(hote, port, utilisateur,
                Optional.of(clePrivee).filter(cle -> !cle.isBlank()).map(Path::of),
                Optional.of(motDePasse).filter(mot -> !mot.isBlank()), empreinte, repertoire, Duration.ofSeconds(30)));
    }

    @Bean
    public RecevoirDICLSC recevoirDICLSC(SourceDeFichiers sourceDeFichiersICLSC, DepotMessagesDInterface journal,
                                         ChiffrementDesDonnees chiffrement, TransactionUnique transaction,
                                         DepotFaitsICLSC faits, DepotFichesUsager fiches, DepotUsagers usagers,
                                         ConsulterLesReferentiels referentiels, Clock horloge) {
        return new RecevoirDICLSC(new RecevoirDICLSC.Entrees(sourceDeFichiersICLSC, journal, chiffrement, transaction),
                new RecevoirDICLSC.Registres(faits, fiches, usagers, etablissement -> referentiels.referentiel(
                        etablissement, ReferentielsDeLaFiche.SYSTEME_SOURCE).valeurs()), horloge, UUID::randomUUID);
    }

    @Bean
    public TraiterLesFaitsDICLSC traiterLesFaitsDICLSC(DepotFaitsICLSC faits, DepotUsagers usagers,
                                                       DepotFichesUsager fiches, PorteeDuDossier portee,
                                                       TransactionUnique transaction, RecevoirDICLSC recevoir,
                                                       Clock horloge) {
        return new TraiterLesFaitsDICLSC(new TraiterLesFaitsDICLSC.Sources(faits, usagers, fiches, portee, transaction),
                recevoir, horloge);
    }

    /**
     * L'index patient maître interrogé à l'inscription (critère 19.9, ADR-0111) : MLLP, chiffré en TLS si demandé, délai
     * réglable. Sans hôte, aucun : l'interrogation le dit et l'inscription se fait à la main.
     */
    @Bean
    public EmetteurHl7 emetteurVersLIndexPatient(@Value("${telesoin.interfaces.index-patient.hote:}") String hote,
                                                 @Value("${telesoin.interfaces.index-patient.port:2575}") int port,
                                                 @Value("${telesoin.interfaces.index-patient.tls:false}") boolean tls,
                                                 @Value("${telesoin.interfaces.index-patient.encodage:UTF-8}")
                                                 String encodage,
                                                 @Value("${telesoin.interfaces.index-patient.delai-secondes:10}")
                                                 int delai) {
        if (hote.isBlank()) {
            return message -> {
                throw new IndexPatientIndisponible("Aucun index patient n'est configuré : inscrivez la personne à la "
                        + "main.");
            };
        }
        return new EmetteurMllp(new EmetteurMllp.Destination(hote, port, Charset.forName(encodage),
                Duration.ofSeconds(delai), tls ? javax.net.ssl.SSLSocketFactory.getDefault()
                : javax.net.SocketFactory.getDefault()));
    }

    @Bean
    public InterrogerLIndexPatient interrogerLIndexPatient(EmetteurHl7 emetteurVersLIndexPatient,
                                                           DepotMessagesDInterface journal,
                                                           ChiffrementDesDonnees chiffrement, DepotUsagers usagers,
                                                           DepotFichesUsager fiches,
                                                           ConsulterLesReferentiels referentiels,
                                                           TransactionUnique transaction,
                                                           ParametresDEtablissement parametres, Clock horloge) {
        return new InterrogerLIndexPatient(new InterrogerLIndexPatient.Sorties(emetteurVersLIndexPatient, journal,
                chiffrement, UUID::randomUUID), new InterrogerLIndexPatient.Registres(usagers, fiches,
                etablissement -> referentiels.referentiel(etablissement, ReferentielsDeLaFiche.SYSTEME_SOURCE).valeurs(),
                transaction), parametres::fuseau, horloge);
    }

    /**
     * Le DCI destinataire des notes d'intervention (critère 19.10, ADR-0066) : MLLP, chiffré en TLS si demandé (magasin
     * de confiance de la JVM). Sans hôte, aucun : une note reste en erreur, conservée, et se réémet une fois le DCI
     * indiqué.
     */
    @Bean
    public EmetteurHl7 emetteurVersLeDci(@Value("${telesoin.interfaces.dci.hote:}") String hote,
                                         @Value("${telesoin.interfaces.dci.port:2575}") int port,
                                         @Value("${telesoin.interfaces.dci.tls:false}") boolean tls,
                                         @Value("${telesoin.interfaces.dci.encodage:UTF-8}") String encodage) {
        if (hote.isBlank()) {
            return message -> {
                throw new IllegalStateException("Aucun DCI n'est configuré pour recevoir les notes.");
            };
        }
        return new EmetteurMllp(new EmetteurMllp.Destination(hote, port, Charset.forName(encodage),
                Duration.ofSeconds(30), tls ? javax.net.ssl.SSLSocketFactory.getDefault()
                : javax.net.SocketFactory.getDefault()));
    }

    @Bean
    public TransmettreAuDci transmettreAuDci(SourcesDCI sources, EmetteurHl7 emetteurVersLeDci,
                                             DepotMessagesDInterface journal, ChiffrementDesDonnees chiffrement,
                                             TransactionUnique transaction, ParametresDEtablissement parametres,
                                             Clock horloge) {
        return new TransmettreAuDci(new TransmettreAuDci.Sorties(sources, emetteurVersLeDci, journal, chiffrement,
                UUID::randomUUID), transaction, parametres::fuseau, horloge);
    }

    /**
     * Le serveur de dépôt d'I-CLSC (critère 2.6, ADR-0064) : SFTP si un hôte est indiqué, sinon aucun — un lot reste
     * alors en erreur, conservé, et se redépose une fois le serveur configuré. La production fournit l'empreinte de la
     * clé d'hôte et une clé privée (ou un mot de passe) par l'environnement, jamais au dépôt de code.
     */
    @Bean
    public DepotDeFichiers depotDeFichiersICLSC(@Value("${telesoin.interfaces.iclsc.hote:}") String hote,
                                                @Value("${telesoin.interfaces.iclsc.port:22}") int port,
                                                @Value("${telesoin.interfaces.iclsc.utilisateur:}") String utilisateur,
                                                @Value("${telesoin.interfaces.iclsc.cle-privee:}") String clePrivee,
                                                @Value("${telesoin.interfaces.iclsc.mot-de-passe:}") String motDePasse,
                                                @Value("${telesoin.interfaces.iclsc.empreinte-hote:}") String empreinte,
                                                @Value("${telesoin.interfaces.iclsc.repertoire:.}") String repertoire) {
        if (hote.isBlank()) {
            return new DepotDeFichiersIndisponible();
        }
        return new DepotDeFichiersSftp(new DepotDeFichiersSftp.Acces(hote, port, utilisateur,
                Optional.of(clePrivee).filter(cle -> !cle.isBlank()).map(Path::of),
                Optional.of(motDePasse).filter(mot -> !mot.isBlank()), empreinte, repertoire, Duration.ofSeconds(30)));
    }

    @Bean
    public TransmettreAICLSC transmettreAICLSC(SourcesICLSC sources, DepotDeFichiers depotDeFichiersICLSC,
                                               DepotMessagesDInterface journal, ChiffrementDesDonnees chiffrement,
                                               TransactionUnique transaction, Clock horloge) {
        return new TransmettreAICLSC(new TransmettreAICLSC.Sorties(sources, depotDeFichiersICLSC, journal,
                chiffrement), transaction, horloge, UUID::randomUUID);
    }

    @Bean
    public GererLesChangementsDeSituation gererLesChangementsDeSituation(DepotChangementsDeSituation changements,
                                                                         DepotUsagers usagers, PorteeDuDossier portee,
                                                                         TransactionUnique transaction,
                                                                         SuspendreLesServices suspendre, Clock horloge) {
        return new GererLesChangementsDeSituation(new GererLesChangementsDeSituation.Sources(changements, usagers,
                portee, transaction), (contexte, usager, commande) -> UUID.fromString(
                suspendre.suspendre(contexte, usager, commande).identifiant()), horloge);
    }

    @Bean
    public EcouteursHl7 ecouteursHl7(@Value("${telesoin.interfaces.hl7.ecoute:false}") boolean ecoute,
                                     @Value("${telesoin.interfaces.hl7.taille-maximale:1048576}") int tailleMaximale,
                                     @Value("${telesoin.interfaces.hl7.tls.magasin:}") String magasin,
                                     @Value("${telesoin.interfaces.hl7.tls.mot-de-passe:}") String motDePasse,
                                     List<DeclarationDeFlux> declarations, MoteurHl7 moteur,
                                     CompteurDesInterfaces compteur, ParametresDEtablissement parametres,
                                     Clock horloge, CloisonnementDeLaBase cloisonnement) {
        ServerSocketFactory sockets = magasin.isBlank() ? ServerSocketFactory.getDefault() : tls(magasin, motDePasse);
        List<EcouteurMllp> ecouteurs = ecoute ? declarations.stream().map(declaration -> new EcouteurMllp(
                declaration.flux(), new EcouteurMllp.Reglage(declaration.port(), declaration.jeuDeCaracteres(),
                tailleMaximale, sockets, (flux, taille) -> tropVolumineux(flux, taille, compteur, parametres, horloge)),
                (flux, brut) -> recevoirPourLEtablissementDuFlux(cloisonnement, moteur, flux, brut))).toList()
                : List.of();
        return new EcouteursHl7(ecouteurs);
    }

    /**
     * Un message HL7 arrive sur un fil d'écoute, sans session : il est traité restreint à l'établissement que déclare son
     * flux, et la base refuse tout le reste (critère 13.9, ADR-0090).
     */
    static String recevoirPourLEtablissementDuFlux(CloisonnementDeLaBase cloisonnement, MoteurHl7 moteur, FluxHl7 flux,
                                                   String brut) {
        return cloisonnement.restreindreA(flux.etablissement(), () -> moteur.recevoir(flux, brut));
    }

    static String tropVolumineux(FluxHl7 flux, int taille, CompteurDesInterfaces compteur,
                                 ParametresDEtablissement parametres, Clock horloge) {
        compteur.compter(flux.code(), StatutDeMessage.REJETE);
        return new AccuseHl7(MoteurHl7.APPLICATION, UUID.randomUUID().toString(), horloge.instant(),
                parametres.fuseau(flux.etablissement())).accuser(Optional.empty(), CodeDAccuse.AR,
                Optional.of(RefusHl7.rejet(CodeDErreurHl7.TYPE_DE_DONNEE, "",
                        "Message de plus de " + taille + " octets : refusé sans être lu.")));
    }

    /** L'écoute chiffrée par le certificat du magasin PKCS #12 indiqué. */
    static ServerSocketFactory tls(String magasin, String motDePasse) {
        try (InputStream lu = Files.newInputStream(Path.of(magasin))) {
            KeyStore cles = KeyStore.getInstance("PKCS12");
            cles.load(lu, motDePasse.toCharArray());
            KeyManagerFactory gestion = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            gestion.init(cles, motDePasse.toCharArray());
            SSLContext contexte = SSLContext.getInstance("TLSv1.3");
            contexte.init(gestion.getKeyManagers(), null, null);
            return contexte.getServerSocketFactory();
        } catch (IOException | GeneralSecurityException illisible) {
            throw new IllegalStateException("Magasin de clés des interfaces illisible ou invalide (fichier, mot de "
                    + "passe ou format PKCS #12).", illisible);
        }
    }

    /** Les écouteurs MLLP, ouverts au démarrage de l'application et fermés à son arrêt. */
    public static final class EcouteursHl7 implements SmartLifecycle {

        private final List<EcouteurMllp> ecouteurs;
        private final List<EcouteurMllp> ouverts = new ArrayList<>();

        public EcouteursHl7(List<EcouteurMllp> ecouteurs) {
            this.ecouteurs = List.copyOf(ecouteurs);
        }

        @Override
        public synchronized void start() {
            try {
                for (EcouteurMllp ecouteur : ecouteurs) {
                    ouverts.add(ecouteur.demarrer());
                }
            } catch (IOException occupe) {
                throw new UncheckedIOException("Un port d'interface HL7 ne s'ouvre pas.", occupe);
            }
        }

        @Override
        public synchronized void stop() {
            for (EcouteurMllp ouvert : ouverts) {
                try {
                    ouvert.close();
                } catch (IOException ignoree) {
                    // Fermeture à l'arrêt : un port déjà fermé n'empêche pas de fermer les suivants.
                }
            }
            ouverts.clear();
        }

        @Override
        public synchronized boolean isRunning() {
            return !ouverts.isEmpty();
        }

        public List<EcouteurMllp> ouverts() {
            return List.copyOf(ouverts);
        }
    }
}
