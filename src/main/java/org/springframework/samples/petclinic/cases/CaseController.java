/*
 * Copyright 2012-2019 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springframework.samples.petclinic.cases;

import java.io.IOException;
import java.util.*;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.samples.petclinic.export.ArgumentView;
import org.springframework.samples.petclinic.export.ExcelExportService;
import org.springframework.samples.petclinic.export.TreeDiagramService;
import org.springframework.samples.petclinic.system.CustomUserPrincipal;
import org.springframework.samples.petclinic.system.User;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.util.UriComponentsBuilder;

import jakarta.validation.Valid;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
class CaseController {

	private static final String VIEWS_CASE_CREATE_OR_UPDATE_FORM = "cases/createOrUpdateCaseForm";

	private static final List<String> ROLE_FILTERS = List.of(CaseRole.JUDGE, CaseRole.PLAINTIFF, CaseRole.DEFENDANT);

	private final CaseRepository cases;

	private final ExcelExportService excelExportService;

	private final ArgumentRepository argumentRepository;

	private final TreeDiagramService treeService;

	private final CaseRoleService caseRoleService;

	private final CaseRoleRepository caseRoleRepository;

	public CaseController(CaseRepository clinicService, ExcelExportService excelExportService,
			ArgumentRepository argumentRepository, TreeDiagramService treeService, CaseRoleService caseRoleService,
			CaseRoleRepository caseRoleRepository) {
		this.caseRoleService = caseRoleService;
		this.caseRoleRepository = caseRoleRepository;
		this.cases = clinicService;
		this.excelExportService = excelExportService;
		this.argumentRepository = argumentRepository;
		this.treeService = treeService;
	}

	@InitBinder
	public void setAllowedFields(WebDataBinder dataBinder) {
		dataBinder.setDisallowedFields(BindingRules.disallowed("id", "*.id"));
	}

	@ModelAttribute("case")
	public Case loadCase(@PathVariable(name = "caseId", required = false) Integer caseId,
			@AuthenticationPrincipal CustomUserPrincipal principal) {
		if (caseId == null) {
			Case aCase = new Case();
			aCase.setUser(principal.getUser());
			return aCase;
		}
		Case aCase = this.cases.findById(caseId)
			.orElseThrow(() -> new IllegalArgumentException("Case not found with id: " + caseId
					+ ". Please ensure the ID is correct " + "and the case exists in the database."));
		aCase.setJudgeEmail(caseRoleService.emailOf(caseId, CaseRole.JUDGE));
		aCase.setDefendantEmail(caseRoleService.emailOf(caseId, CaseRole.DEFENDANT));
		return aCase;
	}

	private boolean rejectInvalidParties(Case aCase, User creator, BindingResult result) {
		caseRoleService.validateParties(creator, aCase.getJudgeEmail(), aCase.getDefendantEmail())
			.forEach((field, code) -> result.rejectValue(field, code, code));
		return result.hasErrors();
	}

	private String caseForm(Case aCase, Model model) {
		model.addAttribute("partyEmails", caseRoleService.selectableEmails(aCase.getUser()));
		return VIEWS_CASE_CREATE_OR_UPDATE_FORM;
	}

	@GetMapping("/cases/new")
	public String initCreationForm(@ModelAttribute("case") Case aCase, Model model) {
		return caseForm(aCase, model);
	}

	@PostMapping("/cases/new")
	public String processCreationForm(@Valid Case aCase, BindingResult result, RedirectAttributes redirectAttributes,
			@AuthenticationPrincipal CustomUserPrincipal principal, Model model) {
		if (!result.hasErrors()) {
			rejectInvalidParties(aCase, principal.getUser(), result);
		}
		if (result.hasErrors()) {
			redirectAttributes.addFlashAttribute("error", "There was an error in creating the case.");
			return caseForm(aCase, model);
		}
		aCase.setUser(principal.getUser());
		this.cases.save(aCase);
		caseRoleService.assignInitial(aCase, principal.getUser(), aCase.getJudgeEmail(), aCase.getDefendantEmail());
		redirectAttributes.addFlashAttribute("message", "Created.");
		return "redirect:/cases/" + aCase.getId();
	}

	@GetMapping("/cases/{caseId}/export")
	@PreAuthorize("@caseSecurity.checkCaseView(#caseId, authentication)")
	public void exportExcel(HttpServletResponse response, @Valid Case aCase, @PathVariable("caseId") int caseId)
			throws IOException {
		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		response.setHeader("Content-Disposition", "attachment; filename=case-" + aCase.getId() + ".xlsx");

		List<List<String>> data = new ArrayList<>();
		data.add(List.of("ID", "Argument", "Predicate", "inference", "Premise"));
		for (Argument rootArument : argumentRepository.findRootAruments(aCase.getId())) {
			List<String> map = new ArrayList<>();
			map.add(rootArument.getId().toString());
			map.add("argument");
			map.add(rootArument.getPredicate());
			map.add(" ,protože/because");
			map.add(rootArument.getPremise());
			// data.add(TreeMap.("ID", "", "Argument", "A1", "predikát (P)", "P1: Chodec
			// měl vhodnou obuv", "inference",
			// " ,protože/because", "premisa (Z)", "Z1: podrážka boty měla hrubý vzorek.
			// "));
			data.add(map);
			Set<Argument> attacks = rootArument.getAttacks();
			for (Argument attack : attacks) {
				map = new LinkedList<>();
				map.add(attack.getId().toString());
				map.add("attack");
				map.add(attack.getPredicate());
				map.add(" ,protože/because");
				map.add(attack.getPremise());
				data.add(map);
			}
		}
		// List<Map<String, Object>> data = List
		// .of(Map.of("ID", "p.A1.P1.Z1", "Argument", "A1", "predikát (P)", "P1: Chodec
		// měl vhodnou obuv", "inference",
		// " ,protože/because", "premisa (Z)", "Z1: podrážka boty měla hrubý vzorek. "));

		byte[] excelData = excelExportService.generateExcel(data);
		response.getOutputStream().write(excelData);
	}

	@GetMapping("/cases/{caseId}/tree")
	@PreAuthorize("@caseSecurity.checkCaseView(#caseId, authentication)")
	public String viewDashboard(Model model, @Valid Case aCase, @PathVariable("caseId") int caseId) {
		ArgumentView treeData = treeService.generateTreeForCase(aCase.getId());
		model.addAttribute("tree", treeData);
		return "reports/tree";
	}

	/** The search form was merged into the case list. */
	@GetMapping("/cases/find")
	public String initFindForm() {
		return "redirect:/cases";
	}

	@PreAuthorize("@caseSecurity.checkCaseOwner(#caseId, authentication)")
	@GetMapping("/cases/{caseId}/edit")
	public String initUpdateCaseForm(@PathVariable("caseId") int caseId, @ModelAttribute("case") Case aCase,
			Model model) {
		return caseForm(aCase, model);
	}

	@PreAuthorize("@caseSecurity.checkCaseOwner(#caseId, authentication)")
	@PostMapping("/cases/{caseId}/edit")
	public String processUpdateCaseForm(@Valid Case aCase, BindingResult result, @PathVariable("caseId") int caseId,
			RedirectAttributes redirectAttributes, @AuthenticationPrincipal CustomUserPrincipal principal,
			Model model) {
		if (!result.hasErrors()) {
			rejectInvalidParties(aCase, aCase.getUser(), result);
		}
		if (result.hasErrors()) {
			redirectAttributes.addFlashAttribute("error", "There was an error in updating the case.");
			return caseForm(aCase, model);
		}

		if (aCase.getId() != caseId) {
			result.rejectValue("id", "mismatch", "The case ID in the form does not match the URL.");
			redirectAttributes.addFlashAttribute("error", "Case ID mismatch. Please try again.");
			return "redirect:/cases/{caseId}/edit";
		}

		aCase.setId(caseId);
		// keep the original creator: the form does not carry the owner
		aCase.setUser(this.cases.findById(caseId).orElseThrow().getUser());
		this.cases.save(aCase);
		caseRoleService.updateParties(aCase, aCase.getJudgeEmail(), aCase.getDefendantEmail());
		redirectAttributes.addFlashAttribute("message", "Case Values Updated");
		return "redirect:/cases/{caseId}";
	}

	@PreAuthorize("@caseSecurity.checkCaseOwner(#caseId, authentication)")
	@PostMapping("/cases/{caseId}/delete")
	public String deleteCase(@PathVariable("caseId") int caseId, RedirectAttributes redirectAttributes) {
		this.cases.deleteWithContents(caseId);
		redirectAttributes.addFlashAttribute("caseDeleted", true);
		return "redirect:/cases";
	}

	/**
	 * Displays a case.
	 * @param caseId the ID of the case to display
	 * @return a ModelMap with the model attributes for the view
	 */
	// Dynamically passes the ID and Google Principal email to your custom bean
	@PreAuthorize("@caseSecurity.checkCaseView(#caseId, authentication)")
	@GetMapping("/cases/{caseId}")
	public ModelAndView showCase(@PathVariable("caseId") int caseId,
			@AuthenticationPrincipal CustomUserPrincipal principal) {
		ModelAndView mav = new ModelAndView("cases/caseDetails");
		Optional<Case> optionalCase = this.cases.findById(caseId);
		Case aCase = optionalCase.orElseThrow(() -> new IllegalArgumentException(
				"Case not found with id: " + caseId + ". Please ensure the ID is correct "));
		mav.addObject(aCase);
		List<Argument> rootAruments = argumentRepository.findRootAruments(caseId);
		rootAruments.sort(Comparator.comparingInt(a -> a.getEvaluations().size()));
		mav.addObject("rootAruments", rootAruments);
		mav.addObject("caseRoles", caseRoleRepository.findByCaseId(caseId));
		// an admin without a role in the case may only read it
		mav.addObject("canContribute",
				caseRoleRepository.findByCaseIdAndUserId(caseId, principal.getUser().getId()).isPresent());

		return mav;
	}

	/**
	 * Cases
	 */

	@GetMapping("/cases")
	public String processFindForm(@RequestParam(defaultValue = "1") int page,
			@RequestParam(required = false) String role, Case aCase, BindingResult result, Model model,
			@AuthenticationPrincipal CustomUserPrincipal principal) {
		// user-controlled: PageRequest.of rejects negative indexes
		page = Math.max(page, 1);
		// parameterless GET request returns all of the user's cases
		if (aCase.getName() == null) {
			aCase.setName(""); // empty string signifies broadest possible search
		}

		// only the three known roles are accepted as a filter
		String roleFilter = role != null && ROLE_FILTERS.contains(role) ? role : null;
		Long userId = principal.getUser().getId();
		Page<Case> casesResult = findPaginatedCases(page, aCase.getName(), principal.getUser(), roleFilter);
		model.addAttribute("query", aCase.getName());
		model.addAttribute("roleFilter", roleFilter);
		model.addAttribute("pagerParams", pagerParams(aCase.getName(), roleFilter));
		model.addAttribute("roleFilters", ROLE_FILTERS);
		Map<Integer, String> roleByCase = new HashMap<>();
		if (casesResult.hasContent()) {
			List<Integer> ids = casesResult.getContent().stream().map(Case::getId).toList();
			caseRoleRepository.findByUserIdAndCaseIds(userId, ids)
				.forEach(r -> roleByCase.put(r.getCase().getId(), r.getRole().getName()));
		}
		model.addAttribute("roleByCase", roleByCase);
		return addPaginationModelCases(page, model, casesResult);
	}

	private String addPaginationModelCases(int page, Model model, Page<Case> paginated) {
		List<Case> listCases = paginated.getContent();
		model.addAttribute("currentPage", page);
		model.addAttribute("totalPages", paginated.getTotalPages());
		model.addAttribute("totalItems", paginated.getTotalElements());
		model.addAttribute("listCases", listCases);
		return "cases/casesList";
	}

	/** Encoded "&name=…&role=…" suffix for pager links; empty values are left out. */
	static String pagerParams(String name, String role) {
		UriComponentsBuilder params = UriComponentsBuilder.newInstance();
		if (name != null && !name.isEmpty()) {
			params.queryParam("name", name);
		}
		if (role != null) {
			params.queryParam("role", role);
		}
		String query = params.build().encode().getQuery();
		return query == null ? "" : "&" + query;
	}

	/**
	 * Makes LIKE wildcards in user input literal (see the ESCAPE clause in the queries).
	 */
	static String escapeLike(String text) {
		return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

	private Page<Case> findPaginatedCases(int page, String name, User user, String role) {
		int pageSize = 10;
		Pageable pageable = PageRequest.of(page - 1, pageSize);
		if (role != null) {
			return cases.searchByNameAndMemberRole(escapeLike(name), user.getId(), role, pageable);
		}
		if (user.isAdmin()) {
			return cases.searchByName(escapeLike(name), pageable);
		}
		return cases.searchByNameAndMember(escapeLike(name), user.getId(), pageable);
	}

}
