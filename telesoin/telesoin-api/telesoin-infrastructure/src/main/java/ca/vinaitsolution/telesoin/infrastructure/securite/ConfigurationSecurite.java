package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.application.donnees.ComptesEnVigueur;
import ca.vinaitsolution.telesoin.infrastructure.web.ReponseProbleme;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

/**
 * Chaîne de sécurité de l'API.
 *
 * <p>Trois principes, dans l'ordre où ils comptent :
 *
 * <ol>
 *   <li><strong>Refus par défaut.</strong> {@code anyRequest().authenticated()} ferme tout ce qui
 *       n'est pas explicitement ouvert. Ajouter un contrôleur ne crée donc pas, par inadvertance,
 *       un point d'entrée public ;</li>
 *   <li><strong>Défense en profondeur.</strong> Cette configuration filtre grossièrement par rôle ;
 *       les contrôleurs le refont par annotation ; et le domaine vérifie enfin l'établissement et
 *       le consentement. Aucune de ces trois barrières ne suffit seule — celle du domaine est la
 *       seule à connaître l'usager visé ;</li>
 *   <li><strong>Une session qui ne survit pas à son compte.</strong> La session HTTP porte
 *       l'identité, renouvelée à l'ouverture contre la fixation; chaque requête relit son compte
 *       ({@link FiltreSessionEnVigueur}), et celle d'un compte détruit est refusée sans attendre
 *       l'expiration (FONC-S06, FONC-S07).</li>
 * </ol>
 */
@Configuration
@EnableMethodSecurity
public class ConfigurationSecurite {

    /**
     * Le filtre d'en-têtes de développement est-il actif ?
     *
     * <p>Faux par défaut. Vrai, il accepte l'identité — et l'établissement — telle que l'appelant
     * la déclare : le cloisonnement redevient ouvert à la porte. Il n'est vrai que dans le profil
     * de développement et pour les essais automatisés, et un essai vérifie qu'à faux, aucun en-tête
     * n'authentifie quoi que ce soit.
     */
    private final boolean entetesDeDeveloppement;

    /** Les comptes que chaque requête d'une session relit avant d'être servie. */
    private final ComptesEnVigueur comptesEnVigueur;

    /** Le dossier en vigueur d'une session d'usager ouverte au dossier conservé d'une fusion (US-647). */
    private final ca.vinaitsolution.telesoin.application.identite.DossiersEnVigueur dossiersEnVigueur;

    /** Horloge des durées de session : inactivité, revalidation, fraîcheur de la preuve d'identité. */
    private final java.time.Clock horloge;

    /** Toute fermeture de session passe par elle, et laisse sa trace au journal (ADR-0031). */
    private final FermetureDeSession fermeture;

    public ConfigurationSecurite(
            @org.springframework.beans.factory.annotation.Value(
                    "${telesoin.securite.entetes-de-developpement:false}")
            boolean entetesDeDeveloppement, ComptesEnVigueur comptesEnVigueur, java.time.Clock horloge,
            FermetureDeSession fermeture,
            ca.vinaitsolution.telesoin.application.identite.DossiersEnVigueur dossiersEnVigueur) {
        this.entetesDeDeveloppement = entetesDeDeveloppement;
        this.comptesEnVigueur = comptesEnVigueur;
        this.dossiersEnVigueur = dossiersEnVigueur;
        this.horloge = horloge;
        this.fermeture = fermeture;
    }

    @Bean
    public SecurityFilterChain chaineDeSecurite(HttpSecurity http,
            ca.vinaitsolution.telesoin.application.debit.ConsommerUnQuota quotas,
            ca.vinaitsolution.telesoin.infrastructure.debit.ReglesDeQuota regles,
            ca.vinaitsolution.telesoin.application.plateforme.vhp.GardeDuModuleVhp gardeVhp,
            @org.springframework.beans.factory.annotation.Qualifier("handlerExceptionResolver")
            org.springframework.web.servlet.HandlerExceptionResolver gestionnaire) throws Exception {
        return http
                /*
                 * Anti-rejeu de formulaire, conditionné au mode d'authentification.
                 *
                 * Le risque n'existe que lorsque le navigateur porte une créance ambiante — ici, le
                 * témoin de session : un site tiers peut alors faire émettre une requête
                 * authentifiée à l'insu de l'utilisateur. Avec les en-têtes de développement, aucune
                 * créance n'est ambiante, et il n'y a rien à forger.
                 *
                 * Le jeton voyage dans un témoin lisible par le script, comme l'attend le client
                 * Angular, qui le renvoie dans « X-XSRF-TOKEN ».
                 */
                .csrf(csrf -> {
                    if (entetesDeDeveloppement) {
                        csrf.disable();
                    } else {
                        csrf.csrfTokenRepository(temoinDuJetonAntiRejeu())
                                /*
                                 * Le jeton est résolu à chaque requête plutôt qu'à la demande.
                                 *
                                 * Depuis Spring Security 6, sa résolution est différée : le témoin
                                 * n'est écrit que si quelque chose le réclame, et le client n'en
                                 * dispose donc pas avant sa première écriture — qui échoue. Le
                                 * défaut ne se voit qu'à la première tentative d'enregistrement.
                                 */
                                .csrfTokenRequestHandler(
                                        new org.springframework.security.web.csrf
                                                .CsrfTokenRequestAttributeHandler())
                                /*
                                 * L'ouverture de session en est dispensée, et il faut le justifier :
                                 * l'anti-rejeu protège une créance ambiante, or il n'y en a aucune
                                 * avant la connexion. Exiger un jeton pour l'obtenir reviendrait à
                                 * demander la clé pour entrer chercher la clé.
                                 */
                                .ignoringRequestMatchers(
                                        org.springframework.security.web.servlet.util.matcher
                                                .PathPatternRequestMatcher.withDefaults().matcher(
                                                        org.springframework.http.HttpMethod.POST,
                                                        "/api/session"),
                                        // Même raison pour la seconde étape : le jeton anti-rejeu
                                        // est rendu par la première, mais l'écran de saisie du
                                        // code n'a pas rechargé la page entre les deux.
                                        org.springframework.security.web.servlet.util.matcher
                                                .PathPatternRequestMatcher.withDefaults().matcher(
                                                        org.springframework.http.HttpMethod.POST,
                                                        "/api/session/second-facteur"),
                                        // FONC-S05 : l'accusé de fin de contrat est donné sans
                                        // session, donc sans créance ambiante à protéger; ce qui
                                        // l'autorise est l'empreinte de l'archive, qu'un site tiers
                                        // ne connaît pas.
                                        org.springframework.security.web.servlet.util.matcher
                                                .PathPatternRequestMatcher.withDefaults().matcher(
                                                        org.springframework.http.HttpMethod.POST,
                                                        "/api/fin-de-contrat/accuse-de-reception"),
                                        // ADR-0126 : les événements du fournisseur de signature arrivent de son
                                        // serveur, sans session ni créance ambiante; ce qui les autorise est la
                                        // signature HMAC horodatée de leur corps, vérifiée par le contrôleur.
                                        org.springframework.security.web.servlet.util.matcher
                                                .PathPatternRequestMatcher.withDefaults().matcher(
                                                        org.springframework.http.HttpMethod.POST,
                                                        "/api/integrations/vinasign/evenements"),
                                        // US-643 (ADR-0244) : l'activation précède tout compte, donc toute créance
                                        // ambiante; ce qui l'autorise est le jeton du lien, le code de remise et la
                                        // date de naissance. L'enrôlement qui la suit ne touche que le compte retenu
                                        // en session par elle, et exige un code tiré d'un secret qu'aucun site tiers
                                        // ne peut lire.
                                        org.springframework.security.web.servlet.util.matcher
                                                .PathPatternRequestMatcher.withDefaults().matcher(
                                                        org.springframework.http.HttpMethod.POST,
                                                        "/api/activation"),
                                        org.springframework.security.web.servlet.util.matcher
                                                .PathPatternRequestMatcher.withDefaults().matcher(
                                                        org.springframework.http.HttpMethod.POST,
                                                        "/api/activation/second-facteur/**"),
                                        org.springframework.security.web.servlet.util.matcher
                                                .PathPatternRequestMatcher.withDefaults().matcher(
                                                        org.springframework.http.HttpMethod.POST,
                                                        "/api/activation/second-facteur"),
                                        // US-649 (ADR-0264) : l'activation par l'identité numérique précède tout
                                        // compte, comme l'activation par mot de passe; elle n'ouvre rien elle-même,
                                        // ne fait que retenir l'aller-retour en session, et le compte ne s'ouvre qu'au
                                        // retour du fournisseur, sur la demande retenue (état, nonce, PKCE).
                                        org.springframework.security.web.servlet.util.matcher
                                                .PathPatternRequestMatcher.withDefaults().matcher(
                                                        org.springframework.http.HttpMethod.POST,
                                                        "/api/activation/identite-numerique"),
                                        // US-650 (ADR-0244) : la demande d'accès au portail précède tout compte, donc
                                        // toute créance ambiante; elle n'ouvre rien, n'envoie rien et répond toujours
                                        // le même accusé. Un site tiers qui la forgerait n'apprendrait rien et ne
                                        // ferait qu'ajouter une demande à la file, ce que le défi et le frein bornent.
                                        org.springframework.security.web.servlet.util.matcher
                                                .PathPatternRequestMatcher.withDefaults().matcher(
                                                        org.springframework.http.HttpMethod.POST,
                                                        "/api/demandes-d-acces"));
                    }
                })
                // La session existe désormais : c'est elle qui porte l'identité, et le témoin qui
                // la désigne est « HttpOnly ». Rien de ce qui identifie l'utilisateur n'est lisible
                // par le script de la page.
                // Stratégie explicite : seule la connexion ouvre et enregistre une session — EtablirLaSessionHttp
                // renouvelle l'identifiant (fixation) puis dépose le contexte. Le filtre de gestion des sessions de
                // Spring, retiré ainsi, déposait en session toute authentification qu'il n'y trouvait pas, celle des
                // en-têtes de développement comprise; le garde des comptes en vigueur refusait ensuite par 401 la
                // requête qui renvoyait le témoin. Création de session : au besoin (défaut de Spring).
                .sessionManagement(session -> session.requireExplicitAuthenticationStrategy(true))
                .headers(entetes -> entetes
                        .frameOptions(cadre -> cadre.deny())
                        .contentTypeOptions(Customizer.withDefaults())
                        .referrerPolicy(politique -> politique
                                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)))
                .authorizeHttpRequests(acces -> acces
                        // Réexpéditions internes du conteneur de servlets, à ne pas resoumettre à
                        // l'autorisation. Sans cette ligne, Tomcat réexpédie vers /error après un
                        // refus ; le filtre d'identité ne rejoue pas sur cette répartition, la
                        // requête redevient anonyme, et le 401 de /error ÉCRASE le 403 légitime.
                        // Tout refus d'autorisation se présentait donc au client comme un défaut
                        // d'authentification — l'invitant à se reconnecter au lieu de lui dire
                        // qu'il n'a pas le droit.
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.ASYNC).permitAll()
                        // Ouverture de session : c'est la porte, elle ne peut pas être fermée à
                        // clé de l'intérieur. Le refus vient du cas d'utilisation, pas d'ici.
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/session")
                            .permitAll()
                        /*
                         * La seconde étape est encore la porte : on n'y est pas authentifié.
                         *
                         * Exiger une authentification ici reviendrait à demander d'avoir fini de
                         * se connecter pour pouvoir finir de se connecter. Le refus vient du
                         * contrôleur, qui exige une connexion en attente dans la session, et du
                         * cas d'utilisation, qui vérifie le code — jamais d'un filtre qui ne sait
                         * rien de l'un ni de l'autre.
                         */
                        .requestMatchers(org.springframework.http.HttpMethod.POST,
                                "/api/session/second-facteur")
                            .permitAll()
                        /*
                         * Connexion fédérée : la porte, encore, et par définition sans session.
                         *
                         * Les trois adresses sont en lecture seule et n'exposent rien d'un compte.
                         * « /depart » ne fait que retenir un état imprévisible dans la session ;
                         * « /retour » est l'adresse que le navigateur atteint sur redirection du
                         * fournisseur — l'exiger authentifiée demanderait d'avoir fini de se
                         * connecter pour pouvoir se connecter. Le refus vient du cas
                         * d'utilisation, qui compare l'état et cherche un compte correspondant.
                         */
                        .requestMatchers(org.springframework.http.HttpMethod.GET,
                                "/api/session/federation", "/api/session/federation/**")
                            .permitAll()
                        /*
                         * FONC-S05 — accusé de réception de fin de contrat : l'établissement est en
                         * clôture et n'ouvre plus de sessions (DYN-SA-02). Le refus vient du cas
                         * d'utilisation, qui exige l'empreinte de l'archive remise.
                         */
                        .requestMatchers(org.springframework.http.HttpMethod.POST,
                                "/api/fin-de-contrat/accuse-de-reception")
                            .permitAll()
                        /*
                         * Critère 11.3 (ADR-0098) — flux OData des vues analytiques, en lecture seule : lu par
                         * l'outil de BI de l'établissement (Power BI, Excel), sans session, avec un compte de
                         * lecture PostgreSQL en authentification de base. Le refus vient du cas d'utilisation,
                         * qui fait vérifier les identifiants par la base elle-même, freine les essais, exige
                         * l'activation du flux par l'établissement et journalise chaque lecture.
                         */
                        .requestMatchers(org.springframework.http.HttpMethod.GET,
                                "/api/analytique/odata", "/api/analytique/odata/**")
                            .permitAll()
                        /*
                         * Critère 4.8 (ADR-0126) — événements signés du fournisseur de signature (webhooks de
                         * VinaSign) : émis par son serveur, sans session. Le refus vient du contrôleur, qui exige la
                         * signature HMAC-SHA256 du corps par le secret partagé, horodatée de moins de cinq minutes;
                         * un événement ne fait que changer l'état d'une signature ouverte, jamais consigner un acte.
                         */
                        .requestMatchers(org.springframework.http.HttpMethod.POST,
                                "/api/integrations/vinasign/evenements")
                            .permitAll()
                        /*
                         * US-643 (ADR-0244) — activation du compte du portail par l'usager ou son proche : la porte
                         * d'un compte qui n'existe pas encore. Le refus vient du cas d'utilisation, indifférencié, qui
                         * exige le jeton, le code de remise et la date de naissance; puis l'enrôlement du second
                         * facteur, pour le seul compte que l'activation a retenu en session.
                         */
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/activation",
                                "/api/activation/second-facteur", "/api/activation/second-facteur/confirmation")
                            .permitAll()
                        /*
                         * US-649 (ADR-0264) — identité numérique citoyenne : les offres, le départ et le retour de la
                         * connexion, en lecture comme ceux de la fédération du personnel, et le départ de l'activation.
                         * Le refus vient des cas d'utilisation : la preuve de l'invitation à l'activation, l'état et la
                         * liaison établie à l'activation au retour.
                         */
                        .requestMatchers(org.springframework.http.HttpMethod.GET,
                                "/api/session/identite-numerique", "/api/session/identite-numerique/**")
                            .permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.POST,
                                "/api/activation/identite-numerique")
                            .permitAll()
                        /*
                         * US-650 (ADR-0244) — demande d'accès au portail par l'usager, qui n'a pas encore de compte :
                         * la liste des établissements en service (publique par nature), un défi anti-robot signé, et
                         * le dépôt dans la file de l'établissement. Rien n'y est refusé selon le dossier : le dépôt
                         * répond toujours le même accusé, et n'ouvre ni n'envoie rien. Le défi (preuve de travail,
                         * champ piège, usage unique) et le frein par adresse et global bornent les envois. La file
                         * elle-même (« /file », « /{id}/… ») reste fermée : authentifiée, puis par permission.
                         */
                        .requestMatchers(org.springframework.http.HttpMethod.GET,
                                "/api/demandes-d-acces/etablissements", "/api/demandes-d-acces/defi")
                            .permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/demandes-d-acces")
                            .permitAll()
                        // Comptes d'accès : administration de son propre établissement, et rien
                        // d'autre. Ce rôle ne donne accès à aucune donnée de santé.
                        .requestMatchers("/api/comptes/**").hasAuthority("ROLE_TS_ADMINISTRATION")
                        // Sondes de disponibilité, interrogées par l'orchestrateur de conteneurs.
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        /*
                         * Critère 1.2 (ADR-0120) — les libellés de l'écran de connexion, pour le traduire avant
                         * qu'on sache qui regarde. Lecture seule, valeurs livrées des seules clés « ecran.connexion. »,
                         * sans surcharge d'établissement : rien que l'application publiée ne montre déjà.
                         */
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/interface/libelles/connexion")
                            .permitAll()
                        /*
                         * Description OpenAPI : authentifiée, et réservée à qui intègre.
                         *
                         * Elle cartographie toutes les adresses qui manipulent des renseignements
                         * de santé. La publier n'aide aucun intégrateur légitime — ils ont un
                         * compte — et donne à qui cherche une prise la liste exacte des portes et
                         * de leurs paramètres. Ce qu'un fabricant d'appareils doit savoir sans
                         * compte tient dans le guide d'intégration, qui ne décrit que les deux
                         * adresses le concernant.
                         */
                        .requestMatchers("/api/openapi/**", "/swagger-ui/**", "/swagger-ui.html")
                            .hasAnyAuthority("ROLE_TS_PILOTAGE", "ROLE_TS_PARC")
                        // Ingestion des appareils : authentifiée par certificat client au niveau du
                        // relais ; l'authentification d'appareil dédiée relève du lot 4.
                        .requestMatchers("/api/ingestion/**").authenticated()
                        // Dépôt d'une trame par un appareil ou une passerelle : authentifié, sans
                        // rôle applicatif — ce n'est pas une personne qui parle. L'usager est déduit
                        // de l'appairage, jamais fourni par l'appelant.
                        .requestMatchers(org.springframework.http.HttpMethod.POST,
                                "/api/objets-connectes/trames").authenticated()
                        /*
                         * DYN-04, DYN-09 : toutes les adresses des objets connectés décident par
                         * permission dans leur cas d'utilisation — appairages et trames
                         * (ConnecterUnAppareil), catalogue, contrat d'intégration, simulation et banc
                         * d'essai (ConsulterLeCatalogueDesAppareils). Le catalogue reste ouvert plus
                         * largement que les appairages : l'administration éprouve un appareil sans
                         * qu'aucune donnée de santé ne lui soit ouverte; c'est la permission qui le
                         * dit désormais, non cette porte.
                         */
                        .requestMatchers("/api/objets-connectes/**").authenticated()
                        /*
                         * Exploitation de la plateforme : le registre des établissements.
                         *
                         * Seule famille d'adresses qui traverse les locataires, et seule habilitée
                         * à le faire. Elle est nommée « exploitation », non « administration » :
                         * l'administration est celle d'un établissement, et confondre les deux
                         * dans un même préfixe confierait la même porte à deux métiers dont l'un
                         * ne doit jamais franchir la cloison que l'autre habite.
                         */
                        .requestMatchers("/api/exploitation/**")
                            .hasAuthority("ROLE_TS_SUPER_ADMIN")
                        /*
                         * Comptes d'un établissement : son administration, et elle seule.
                         *
                         * Le cloisonnement ne tient pas à cette ligne mais au cas d'utilisation,
                         * qui prend l'établissement dans le contexte et jamais dans la demande.
                         * Cette porte dit simplement qui a le droit de frapper.
                         */
                        // DYN-04 : ces fonctions décident par permission, dans le cas d'utilisation;
                        // un rôle personnalisé qui la porte doit pouvoir y entrer sans le rôle codé.
                        .requestMatchers("/api/administration/roles/**", "/api/administration/referentiels/**",
                                "/api/administration/parametres/**", "/api/administration/donnees/**",
                                "/api/administration/cycles-de-vie/**", "/api/administration/comptes/**",
                                // Devis 16.7 (ADR-0037) : accès de soutien, par permission.
                                "/api/administration/soutien/**",
                                // Critère 1.2 (ADR-0087) : libellés de l'interface, par permission.
                                "/api/administration/libelles/**",
                                // Critères 8.4 et 19.2 (ADR-0096) : clients de l'API d'échange externe, par permission.
                                "/api/administration/clients-externes/**",
                                // Critère 8.3 (ADR-0141) : règles par type de prestataire, par permission.
                                "/api/administration/regles-des-types-de-partenaires/**",
                                // Critère 19.13 (ADR-0128) : import des dossiers de démarrage, par permission.
                                "/api/administration/import-de-demarrage/**")
                            .authenticated()
                        .requestMatchers("/api/administration/**")
                            .hasAuthority("ROLE_TS_ADMINISTRATION")
                        // Mon compte : ouvert à tout compte authentifié, quel que soit son rôle.
                        // C'est l'écran d'un usager ou d'un proche aidant, qui n'ont accès à
                        // presque rien d'autre — et il ne rend que ce qui concerne l'appelant.
                        // US-105 : chacun peut savoir quels écrans il peut ouvrir.
                        // FONC-T06 : et quels modules son établissement offre — rien d'un autre.
                        .requestMatchers("/api/navigation", "/api/navigation/modules").authenticated()
                        // FONC-S12 : la version servie et les notes de livraison, pour tous.
                        .requestMatchers("/api/nouveautes").authenticated()
                        // Devis 14.8 (ADR-0187) : les travaux annoncés, montrés en bandeau à tout compte.
                        .requestMatchers("/api/travaux-annonces").authenticated()
                        // Devis 14.1, 14.2 (ADR-0105) : demandes de soutien de l'établissement; la permission
                        // (plateforme.billetterie.demander) se vérifie dans le cas d'utilisation.
                        .requestMatchers("/api/soutien/**").authenticated()
                        // ADR-0204 : les modules de son propre établissement; la permission
                        // (plateforme.modules.activer) se vérifie dans le cas d'utilisation.
                        .requestMatchers("/api/etablissement/**").authenticated()
                        // US-630 (ADR-0250) : les relevés de facturation de son établissement; la permission
                        // (plateforme.facturation-des-usagers.consulter) se vérifie dans le cas d'utilisation, qui
                        // refuse aussi le superadmin.
                        .requestMatchers("/api/facturation-des-usagers/**").authenticated()
                        // Critère 1.2 (ADR-0087) : les libellés de l'interface de son établissement, pour tous.
                        .requestMatchers("/api/interface/libelles").authenticated()
                        // DYN-07 : la saisie d'un formulaire décide par permission dans le cas
                        // d'utilisation, comme l'administration des rôles.
                        .requestMatchers("/api/formulaires/**").authenticated()
                        // US-203 : une liste de choix se lit par toute personne authentifiée; le
                        // cas d'utilisation vérifie que le module du référentiel est offert.
                        .requestMatchers("/api/referentiels/**").authenticated()
                        .requestMatchers("/api/mon-compte").authenticated()
                        // Critère 1.2 (ADR-0120) : sa propre langue d'interface, et seulement la sienne.
                        .requestMatchers("/api/mon-compte/langue").authenticated()
                        /*
                         * DYN-04 (élément 4) : ces fonctions décident par permission dans leur cas
                         * d'utilisation. La porte du transport ne peut plus filtrer par rôle codé,
                         * sinon un rôle personnalisé qui porte la permission resterait dehors.
                         *
                         * La lecture du dossier de santé n'est plus une exception (FONC-T01, DYN-09) :
                         * sa vue d'ensemble et sa chronologie exigent la consultation du dossier dans
                         * leur cas d'utilisation, ce qui tient à l'écart l'usager et le proche que le
                         * titre d'accès admet — comme le faisait cette porte par rôle codé. Le
                         * catalogue des rapports n'en est plus une non plus : son cas d'utilisation
                         * n'admet plus que les rôles de cette porte. Les synthèses d'un usager
                         * exigent de même la consultation des interprétations.
                         *
                         * DYN-09 : les autres exceptions sont levées. Les formats d'import, les types
                         * de question et ses propres équipes décident désormais par permission dans
                         * leur cas d'utilisation; les compteurs de tâches et la charge
                         * d'intervention n'admettent plus l'extraction, que cette porte refusait
                         * déjà; l'extraction refuse avant que la réponse en flux ne parte.
                         */
                        .requestMatchers("/api/tableau-bord/**", "/api/alertes/**", "/api/registre-usagers/**",
                                "/api/appels/compteurs", "/api/communication/reglage-des-rappels",
                                "/api/parc/**", "/api/protocoles/**", "/api/questionnaires/**",
                                "/api/organisation/**", "/api/education/**", "/api/interventions/**",
                                "/api/taches/**", "/api/rapports/**", "/api/utilisation/**",
                                "/api/suivis/**", "/api/usagers/*/sante/**", "/api/usagers/*/dossier",
                                "/api/extraction/**", "/api/interpretations/**",
                                "/api/usagers/*/interpretations",
                                // Lot C1 (ADR-0029) : demandes, orientations et listes d'attente décident
                                // par permission et portée d'équipe dans leurs cas d'utilisation.
                                "/api/demandes/**",
                                // Lot E1 (ADR-0033) : horaires, absences et disponibilités décident par
                                // permission et portée d'équipe dans leurs cas d'utilisation.
                                "/api/horaires/**",
                                // Lot E2 (ADR-0040) : planification, assignation et agenda décident par
                                // permission et portée d'équipe dans leurs cas d'utilisation.
                                "/api/planification/**",
                                // Lot G (ADR-0043) : services rendus, corrections et écarts décident par
                                // permission, mécanisme de confirmation et portée d'équipe.
                                "/api/services-rendus/**",
                                // Lot E4 (ADR-0045) : charges de travail et de cas décident par permission
                                // et portée d'équipe.
                                "/api/charges/**",
                                // Lot I (ADR-0047) : répertoire, mandats et portail des partenaires décident par
                                // permission, partenaire rattaché, mandat et portée d'équipe.
                                "/api/partenaires/**", "/api/mandats-partenaires/**", "/api/portail-partenaire/**",
                                // Lot F (ADR-0050) : paquet de tournée et synchronisation des saisies de
                                // terrain décident par permission; chaque saisie rejouée, par les siennes.
                                "/api/terrain/**",
                                // Lot K1 (ADR-0034) : le dictionnaire des interventions et des services décide
                                // par permission dans son cas d'utilisation.
                                "/api/dictionnaire-des-interventions/**",
                                // Lot D2 (ADR-0039) : règles de consignation et champs d'exercice, par
                                // permission dans leur cas d'utilisation.
                                "/api/consignation/**")
                            .authenticated()
                        // La messagerie sert l'équipe, l'usager et ses proches ; comme pour
                        // l'espace usager, c'est le domaine qui tranche à partir des consentements.
                        // Appels : mêmes titulaires que la messagerie — l'équipe, l'usager et ses
                        // proches consentis. Le consentement est vérifié par le domaine.
                        // Profils : chacun modifie le sien, tout le monde lit ceux de son
                        // établissement. C'est le cas d'utilisation qui impose la réflexivité de
                        // l'écriture — elle ne s'exprime pas ici, où le titulaire visé n'est pas
                        // connu de l'adresse.
                        .requestMatchers("/api/profils/**").authenticated()
                        // Lectures d'appels d'un usager (FONC-T01) : historique, appels ouverts,
                        // correspondants décident par le titre d'accès au dossier, que la permission
                        // de consultation qualifie et que la portée d'équipe borne.
                        .requestMatchers(HttpMethod.GET, "/api/appels/usagers/**").authenticated()
                        // Ouvrir et rejoindre un appel (FONC-T01) : décidés par le titre d'accès au
                        // dossier — l'usager, le proche consenti, ou communication.appels.participer
                        // bornée à l'équipe. Les autres gestes sur un appel gardent la porte ci-dessous.
                        .requestMatchers(HttpMethod.POST, "/api/appels", "/api/appels/*/entree").authenticated()
                        .requestMatchers("/api/appels/**")
                            .hasAnyAuthority("ROLE_TS_INTERVENANT", "ROLE_TS_USAGER", "ROLE_TS_PROCHE",
                                    "ROLE_TS_MILIEU_VIE", "ROLE_TS_PILOTAGE", "ROLE_TS_EXTRACTION")
                        /*
                         * Poignée de main du temps réel : authentifiée, comme toute autre requête.
                         *
                         * Elle était ouverte, et l'identité se lisait ensuite dans la trame STOMP
                         * « CONNECT », écrite par le client : n'importe qui pouvait s'y déclarer
                         * n'importe quel utilisateur, de n'importe quel établissement, avec
                         * n'importe quels rôles (ADR-0022). Or un navigateur joint de lui-même le
                         * témoin de session à la poignée de main, qui est une requête HTTP : la
                         * session l'authentifie ici, et la session d'un compte détruit y est refusée
                         * par FiltreSessionEnVigueur, comme partout ailleurs. L'identité de la voie
                         * temps réel est celle de cette requête, et aucune autre
                         * (PoigneeDeMainAuthentifiee).
                         */
                        .requestMatchers("/ws/**").authenticated()
                        // Le pilotage y figure parce qu'il *lit* : le dossier de télésuivi lui
                        // présente le fil et les rappels, et ce filtre les refusait avant même que
                        // le domaine se prononce — l'écran affichait deux « Accès refusé » sur un
                        // dossier qu'il a pourtant le droit de consulter. Ce qu'il ne peut pas
                        // faire — écrire, rejoindre un appel — est refusé par le domaine, où la
                        // règle est lisible et éprouvée.
                        // Ma messagerie (DYN-09) : la permission d'échanger des messages décide dans
                        // le cas d'utilisation, pour exactement les profils que cette porte admettait.
                        // Le fil, la lecture et les rappels d'un usager décident par le titre d'accès
                        // au dossier (AccesAuDossier : l'usager lui-même, l'équipe, le proche
                        // consenti), plus étroit que l'ancienne porte : l'ouvrir n'élargit rien.
                        .requestMatchers("/api/communication/**").authenticated()
                        // Recueillir la décision d'un usager sur l'aide automatisée fait partie de
                        // l'inscription au suivi autant que du soin — d'où l'habilitation élargie,
                        // déclarée avant la règle générale des dossiers qui, elle, l'exclurait.
                        .requestMatchers("/api/usagers/*/consentement-aide")
                            .hasAnyAuthority("ROLE_TS_INTERVENANT", "ROLE_TS_INSCRIPTION")
                        // Demander une synthèse (FONC-T01) : telesurveillance.interpretations.demander,
                        // bornée à l'équipe, décidée dans InterpreterLeDossier.
                        .requestMatchers(HttpMethod.POST, "/api/usagers/*/interpretation").authenticated()
                        .requestMatchers("/api/usagers/**")
                            .hasAnyAuthority("ROLE_TS_INTERVENANT", "ROLE_TS_PILOTAGE")
                        // Aide à l'interprétation : le pilotage lit, l'intervenant statue. Ses
                        // adresses « /api/interpretations » et les synthèses d'un usager décident par
                        // permission (DYN-09), plus haut, comme la demande d'une lecture
                        // (« /api/usagers/{u}/interpretation », FONC-T01).
                        // L'espace usager sert l'usager, ses proches et le personnel du milieu de
                        // vie ; c'est le domaine qui tranche, à partir des consentements en base.
                        /*
                         * L'assistant s'ouvre à qui vit le suivi, non à l'équipe soignante.
                         *
                         * Ce n'est pas une restriction technique mais le sens de la fonction :
                         * elle répond à « qu'attend-on de moi » depuis le domicile. Une
                         * intervenante qui a une question sur un dossier a le dossier lui-même, et
                         * l'aide à l'interprétation pour le relire. Lui ouvrir l'assistant
                         * l'inviterait à lui poser des questions cliniques — précisément ce que
                         * l'assistant refuse de traiter.
                         */
                        .requestMatchers("/api/assistant/**")
                            .hasAnyAuthority("ROLE_TS_USAGER", "ROLE_TS_PROCHE",
                                    "ROLE_TS_MILIEU_VIE")
                        /*
                         * Le mode d'emploi et son guide s'ouvrent à quiconque a une session.
                         *
                         * C'est l'exact opposé de la règle précédente, et pour la même raison :
                         * ce guide-là ne porte sur aucun dossier. Il explique l'outil, à partir
                         * d'un mode d'emploi filtré sur ce que la personne peut ouvrir. Le
                         * restreindre par rôle reviendrait à cacher le mode d'emploi à qui en a
                         * le plus besoin — celui qui arrive.
                         *
                         * Une session reste exigée : le mode d'emploi décrit des écrans internes,
                         * et n'a pas à être lisible sans compte.
                         */
                        .requestMatchers("/api/aide/**").authenticated()
                        /*
                         * Le second facteur se règle par chacun, pour lui-même.
                         *
                         * Aucune habilitation particulière : le facteur protège le compte de qui
                         * l'inscrit, et exiger un rôle reviendrait à réserver la protection à
                         * certains métiers. Le retrait pour autrui, lui, exige l'administration —
                         * la règle est portée par le cas d'utilisation, qui seul sait de quel
                         * compte il s'agit.
                         */
                        .requestMatchers("/api/second-facteur/**").authenticated()
                        /*
                         * Questions de récupération : chacun rédige les siennes.
                         *
                         * Aucune adresse publique, délibérément. Une page présentant les questions
                         * d'un compte à qui saisit un identifiant dirait à n'importe qui si ce
                         * compte existe, et montrerait au passage ce que la personne a rédigé. La
                         * vérification pour autrui exige l'administration ; la règle est portée
                         * par le cas d'utilisation, qui seul sait de quel compte il s'agit.
                         */
                        .requestMatchers("/api/questions-de-recuperation/**").authenticated()
                        // Saisir une mesure (FONC-T01) : l'usager, le proche ou le milieu de vie
                        // consentis à leur titre, le professionnel par
                        // telesurveillance.mesures.saisir-pour-autrui bornée à l'équipe.
                        .requestMatchers(HttpMethod.POST, "/api/espace-usager/*/mesures").authenticated()
                        .requestMatchers("/api/espace-usager/**")
                            .hasAnyAuthority("ROLE_TS_USAGER", "ROLE_TS_PROCHE", "ROLE_TS_MILIEU_VIE",
                                    "ROLE_TS_INTERVENANT")
                        .anyRequest().authenticated())
                // Un défaut d'authentification renvoie 401 sans page de connexion : l'API ne
                // redirige jamais, elle répond.
                // Un refus d'accès (jeton anti-rejeu absent ou périmé, rôle insuffisant) est un problème RFC 9457
                // invariable : la page d'erreur générique y mettait un horodatage à la milliseconde, et deux refus
                // identiques différaient — ce qu'un balayeur lit comme une réponse manipulée (ZAP 40018, C-2026-010).
                .exceptionHandling(gestion -> gestion
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                        .accessDeniedHandler((requete, reponse, refus) -> ReponseProbleme.ecrire(
                                requete, reponse, HttpStatus.FORBIDDEN, "Accès refusé", null)))
                // Dès le contexte chargé de la session, avant toute autre décision : la session d'un
                // compte détruit n'a plus rien à demander.
                .addFilterAfter(new FiltreSessionEnVigueur(comptesEnVigueur, dossiersEnVigueur, fermeture), SecurityContextHolderFilter.class)
                // Puis ses bornes (inactivité, revalidation institutionnelle), puis ses contrôles
                // renforcés (second facteur à enrôler, réauthentification) : une session échue n'a
                // pas à apprendre qu'elle devrait se réauthentifier (ADR-0025).
                .addFilterAfter(new FiltreDureeDeSession(horloge, fermeture), FiltreSessionEnVigueur.class)
                .addFilterAfter(new FiltreProtectionDesActions(horloge), FiltreDureeDeSession.class)
                .addFilterBefore(new FiltreIdentite(entetesDeDeveloppement),
                        UsernamePasswordAuthenticationFilter.class)
                // Devis 19.2 (ADR-0049) : la version de l'API se vérifie avant l'identité, le quota
                // après elle — un client connecté est compté par son compte, non par son adresse.
                .addFilterBefore(new ca.vinaitsolution.telesoin.infrastructure.web.FiltreVersionDeLApi(),
                        FiltreIdentite.class)
                .addFilterAfter(new ca.vinaitsolution.telesoin.infrastructure.debit.FiltreDeQuota(quotas, regles),
                        FiltreIdentite.class)
                // Après le quota : un établissement refusé par VHP reste compté comme un autre (ADR-0271).
                .addFilterAfter(new FiltreDuModuleVhp(gardeVhp, gestionnaire),
                        ca.vinaitsolution.telesoin.infrastructure.debit.FiltreDeQuota.class)
                // Après le filtre d'anti-rejeu, qui a posé le jeton en attribut de requête : lu
                // ici, il est enfin écrit dans le témoin que le client renverra.
                .addFilterAfter(new FiltreJetonAntiRejeu(),
                        org.springframework.security.web.csrf.CsrfFilter.class)
                .build();
    }

    /**
     * Témoin du jeton anti-rejeu : lisible par le script (le client Angular le recopie dans
     * « X-XSRF-TOKEN » — c'est le principe de la double soumission, il ne peut donc pas être HttpOnly),
     * et « SameSite=Lax » : un site tiers ne le reçoit pas. Le balayage ZAP du 2026-11-24 l'a trouvé sans
     * attribut SameSite (ADR-0106).
     */
    private static org.springframework.security.web.csrf.CookieCsrfTokenRepository temoinDuJetonAntiRejeu() {
        org.springframework.security.web.csrf.CookieCsrfTokenRepository depot =
                org.springframework.security.web.csrf.CookieCsrfTokenRepository.withHttpOnlyFalse();
        depot.setCookieCustomizer(temoin -> temoin.sameSite("Lax"));
        return depot;
    }
}
