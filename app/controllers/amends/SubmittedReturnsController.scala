/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package controllers.amends

import connectors.{ObligationsConnector, TaxReturnsConnector}
import controllers.actions.*
import models.returns.TaxReturnObligation
import controllers.helpers.TaxReturnHelper
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.returns.SubmittedReturnsView
import models.requests.IdentifiedRequest
import viewmodels.SubmittedReturnRow
import util.EdgeOfSystem

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class SubmittedReturnsController @Inject() (
  override val messagesApi: MessagesApi,
  identify: IdentifierAction,
  val controllerComponents: MessagesControllerComponents,
  view: SubmittedReturnsView,
  obligationsConnector: ObligationsConnector,
  taxReturnHelper: TaxReturnHelper,
  returnsConnector: TaxReturnsConnector
)(implicit ec: ExecutionContext, edgeOfSystem: EdgeOfSystem)
    extends FrontendBaseController
    with I18nSupport {

  def onPageLoad: Action[AnyContent] =
    identify.async { implicit request =>
      val pptReference = request.pptReference
      for {
        obligations <- obligationsConnector.getFulfilled(pptReference)
        rows        <- buildRows(pptReference, obligations)
      } yield Ok(view(rows))
    }
  private def buildRows(pptReference: String, obligations: Seq[TaxReturnObligation])(implicit
    request: IdentifiedRequest[_]
  ): Future[Seq[SubmittedReturnRow]] =
    Future.traverse(obligations.sortBy(_.fromDate).reverse) { o =>
      val futureReturn       = taxReturnHelper.fetchTaxReturn(pptReference, o.periodKey)
      val futureDDInProgress = returnsConnector.ddInProgress(pptReference, o.periodKey)

      for {
        sr           <- futureReturn
        ddInProgress <- futureDDInProgress
      } yield SubmittedReturnRow(
        o,
        sr.displayReturnJson.chargeReferenceAsString,
        ViewReturnSummaryController.amendCall(o.periodKey, o.tooOldToAmend, ddInProgress.isDdCollectionInProgress)
      )
    }
}
