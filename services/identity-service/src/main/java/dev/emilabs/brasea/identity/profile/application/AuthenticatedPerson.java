package dev.emilabs.brasea.identity.profile.application;

import dev.emilabs.brasea.identity.profile.domain.DisplayName;
import dev.emilabs.brasea.identity.profile.domain.EmailAddress;
import dev.emilabs.brasea.identity.profile.domain.ExternalIdentity;

/** Pessoa já autenticada pelo resource server. Os campos não vêm do corpo da requisição. */
public record AuthenticatedPerson(ExternalIdentity identity, DisplayName suggestedName, EmailAddress email) {}
