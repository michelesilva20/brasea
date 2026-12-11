package dev.emilabs.brasea.operations.menu.adapter.in.web;

import dev.emilabs.brasea.operations.menu.adapter.in.web.MenuHttp.CandidateBody;
import dev.emilabs.brasea.operations.menu.adapter.in.web.MenuHttp.CandidateListBody;
import dev.emilabs.brasea.operations.menu.adapter.in.web.MenuHttp.ItemListBody;
import dev.emilabs.brasea.operations.menu.adapter.in.web.MenuHttp.MenuBody;
import dev.emilabs.brasea.operations.menu.adapter.in.web.MenuHttp.MenuItemBody;
import dev.emilabs.brasea.operations.menu.adapter.in.web.MenuHttp.PlacementBody;
import dev.emilabs.brasea.operations.menu.adapter.in.web.MenuHttp.PlacementListBody;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuQuery;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuSummary;
import dev.emilabs.brasea.operations.menu.application.usecase.AddMenuItems;
import dev.emilabs.brasea.operations.menu.application.usecase.ChangeMenuItemAvailability;
import dev.emilabs.brasea.operations.menu.application.usecase.ChangeMenuItemPrice;
import dev.emilabs.brasea.operations.menu.application.usecase.QueryMenu;
import dev.emilabs.brasea.operations.menu.application.usecase.RemoveMenuItem;
import dev.emilabs.brasea.operations.menu.application.usecase.ReorderMenu;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Cardápio por unidade. Contrato: contracts/openapi/menu.v1.yaml. */
@RestController
@RequestMapping("/api/v1/operations/organizations/{organizationId}")
class MenuController {

  private static final String MENU = "/units/{unitId}/menu";

  private final QueryMenu query;
  private final AddMenuItems add;
  private final ChangeMenuItemPrice price;
  private final ChangeMenuItemAvailability availability;
  private final RemoveMenuItem remove;
  private final ReorderMenu reorder;

  MenuController(
      QueryMenu query, AddMenuItems add, ChangeMenuItemPrice price, ChangeMenuItemAvailability availability,
      RemoveMenuItem remove, ReorderMenu reorder) {
    this.query = query;
    this.add = add;
    this.price = price;
    this.availability = availability;
    this.remove = remove;
    this.reorder = reorder;
  }

  @GetMapping(MENU)
  ResponseEntity<MenuBody> menu(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String unitId,
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String sectionId,
      @RequestParam(required = false) String availability,
      HttpServletRequest http) {
    var request = MenuHttp.request(jwt, organizationId, unitId, http);
    var view = query.menu(request, new MenuQuery(MenuHttp.search(search),
        MenuHttp.filterUuid(sectionId, "sectionId", false), MenuHttp.availability(availability)));
    return MenuHttp.ok(MenuBody.of(view), view.version(), false);
  }

  @GetMapping(MENU + "/summary")
  ResponseEntity<MenuSummary> summary(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String unitId,
      HttpServletRequest http) {
    return MenuHttp.ok(query.summary(MenuHttp.request(jwt, organizationId, unitId, http)), null, false);
  }

  @GetMapping(MENU + "/candidates")
  ResponseEntity<CandidateListBody> candidates(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String unitId,
      @RequestParam(required = false) String search,
      HttpServletRequest http) {
    var request = MenuHttp.request(jwt, organizationId, unitId, http);
    var items = query.candidates(request, MenuHttp.search(search)).stream().map(CandidateBody::of).toList();
    return MenuHttp.ok(new CandidateListBody(items), null, false);
  }

  @PostMapping(MENU + "/items")
  ResponseEntity<ItemListBody> addItems(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String unitId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = MenuHttp.request(jwt, organizationId, unitId, http);
    var result = add.execute(request, idempotencyKey, MenuHttp.productIds(body));
    return MenuHttp.created(new ItemListBody(result.value().stream().map(MenuItemBody::of).toList()), result.replayed());
  }

  @PatchMapping(MENU + "/items/{itemId}")
  ResponseEntity<MenuItemBody> updatePrice(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String unitId,
      @PathVariable String itemId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = MenuHttp.request(jwt, organizationId, unitId, http);
    UUID id = MenuHttp.itemId(itemId);
    Long version = MenuHttp.version(ifMatch);
    String[] unitPrice = MenuHttp.unitPrice(body);
    var command = unitPrice == null
        ? new ChangeMenuItemPrice.Command(true, null, null)
        : new ChangeMenuItemPrice.Command(false, unitPrice[0], unitPrice[1]);
    var view = price.execute(request, id, version, command);
    return MenuHttp.ok(MenuItemBody.of(view), view.version(), false);
  }

  @PostMapping(MENU + "/items/{itemId}/pause")
  ResponseEntity<MenuItemBody> pause(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String unitId,
      @PathVariable String itemId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = MenuHttp.request(jwt, organizationId, unitId, http);
    var result = availability.pause(request, MenuHttp.itemId(itemId), idempotencyKey, MenuHttp.reason(body));
    return MenuHttp.ok(MenuItemBody.of(result.value()), result.value().version(), result.replayed());
  }

  @PostMapping(MENU + "/items/{itemId}/resume")
  ResponseEntity<MenuItemBody> resume(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String unitId,
      @PathVariable String itemId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      HttpServletRequest http) {
    var request = MenuHttp.request(jwt, organizationId, unitId, http);
    var result = availability.resume(request, MenuHttp.itemId(itemId), idempotencyKey);
    return MenuHttp.ok(MenuItemBody.of(result.value()), result.value().version(), result.replayed());
  }

  @PostMapping(MENU + "/items/{itemId}/remove")
  ResponseEntity<Void> remove(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String unitId,
      @PathVariable String itemId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      HttpServletRequest http) {
    var request = MenuHttp.request(jwt, organizationId, unitId, http);
    return MenuHttp.noContent(remove.execute(request, MenuHttp.itemId(itemId), idempotencyKey));
  }

  @PutMapping(MENU + "/order")
  ResponseEntity<MenuBody> reorder(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = MenuHttp.request(jwt, organizationId, unitId, http);
    Long version = MenuHttp.version(ifMatch);
    var view = reorder.execute(request, version, MenuHttp.order(body));
    return MenuHttp.ok(MenuBody.of(view), view.version(), false);
  }

  @GetMapping("/menu-placements")
  ResponseEntity<PlacementListBody> placements(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String productId,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    var request = MenuHttp.request(jwt, organizationId, unitId, http);
    UUID product = MenuHttp.filterUuid(productId, "productId", true);
    var items = query.placements(request, product).stream().map(PlacementBody::of).toList();
    return MenuHttp.ok(new PlacementListBody(product, items), null, false);
  }
}
