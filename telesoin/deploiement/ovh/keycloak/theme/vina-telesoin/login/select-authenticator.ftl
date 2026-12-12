<#--
  Remplace le gabarit select-authenticator.ftl de keycloak.v2 (Keycloak 26.3.5) pour VINA Télésoin (US-631, ADR-0235).
  L'original rend chaque méthode comme un bloc cliquable à la souris seulement (div avec onclick, sans rôle ni
  focus : WCAG 2.1.1 et 4.1.2), et répète le même id de formulaire à chaque méthode. Ici, chaque méthode est un vrai
  bouton d'envoi, atteignable au clavier et nommé par son libellé. À relire à chaque montée de version.
-->
<#import "template.ftl" as layout>
<@layout.registrationLayout displayInfo=false; section>
    <#if section = "header" || section = "show-username">
        <#if section = "header">
            ${msg("loginChooseAuthenticator")}
        </#if>
    <#elseif section = "form">
    <ul class="vina-choix-facteur" role="list">
        <#list auth.authenticationSelections as authenticationSelection>
            <li>
                <form id="kc-select-credential-form-${authenticationSelection?index}" class="kc-select-credential-form" action="${url.loginAction}" method="post">
                    <input type="hidden" name="authenticationExecution" value="${authenticationSelection.authExecId}">
                    <button type="submit" class="vina-choix-facteur__bouton" aria-describedby="vina-choix-facteur-aide-${authenticationSelection?index}">
                        <span class="vina-choix-facteur__titre">${msg('${authenticationSelection.displayName}')}</span>
                        <span class="vina-choix-facteur__aide" id="vina-choix-facteur-aide-${authenticationSelection?index}">${msg('${authenticationSelection.helpText}')}</span>
                    </button>
                </form>
            </li>
        </#list>
    </ul>
    </#if>
</@layout.registrationLayout>
