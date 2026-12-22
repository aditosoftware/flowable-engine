/* Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * 
 *      http://www.apache.org/licenses/LICENSE-2.0
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.flowable.cmmn.engine.impl.history.async.json.transformer;

import static org.flowable.job.service.impl.history.async.util.AsyncHistoryJsonUtil.getStringFromJson;

import org.flowable.cmmn.engine.CmmnEngineConfiguration;
import org.flowable.cmmn.engine.impl.history.async.CmmnAsyncHistoryConstants;
import org.flowable.cmmn.engine.impl.persistence.entity.HistoricCaseInstanceEntity;
import org.flowable.job.service.impl.history.async.transformer.HistoryJsonTransformer;

import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * @author Joram Barrez
 */
public abstract class AbstractHistoryJsonTransformer implements HistoryJsonTransformer {

    protected CmmnEngineConfiguration cmmnEngineConfiguration;
    
    public AbstractHistoryJsonTransformer(CmmnEngineConfiguration cmmnEngineConfiguration) {
        this.cmmnEngineConfiguration = cmmnEngineConfiguration;
    }

    /**
     * Uses the case definition currently stored on the historic case instance, if available.
     * This prevents late-processed async history events from a pre-migration definition
     * from reverting the case definition reference after a migration cascade was applied.
     */
    protected String resolveCaseDefinitionId(ObjectNode historicalData, String caseDefinitionIdField) {
        String caseDefinitionId = getStringFromJson(historicalData, caseDefinitionIdField);
        String caseInstanceId = getStringFromJson(historicalData, CmmnAsyncHistoryConstants.FIELD_CASE_INSTANCE_ID);
        if (caseInstanceId != null) {
            HistoricCaseInstanceEntity historicCaseInstanceEntity = cmmnEngineConfiguration.getHistoricCaseInstanceEntityManager()
                    .findById(caseInstanceId);
            if (historicCaseInstanceEntity != null && historicCaseInstanceEntity.getCaseDefinitionId() != null) {
                return historicCaseInstanceEntity.getCaseDefinitionId();
            }
        }
        return caseDefinitionId;
    }
}
